package com.upigo.app.core.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UserSettings
import com.upigo.app.domain.repository.SettingsRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ReminderSchedulerAndHookTest {

    private class FakeReminderScheduler : ReminderScheduler {
        data class ScheduledCall(
            val itemId: String,
            val title: String,
            val body: String,
            val triggerAtMillis: Long
        )

        val scheduled = mutableListOf<ScheduledCall>()
        val cancelled = mutableListOf<String>()
        var failOnSchedule: Boolean = false

        override fun scheduleReminder(
            itemId: String,
            title: String,
            body: String,
            triggerAtMillis: Long
        ) {
            if (failOnSchedule) {
                throw SecurityException("Simulated alarm rejection")
            }
            scheduled += ScheduledCall(itemId, title, body, triggerAtMillis)
        }

        override fun cancelReminder(itemId: String) {
            cancelled += itemId
        }
    }

    private class FakeSettingsRepository(
        initialLeadMinutes: Int = 60
    ) : SettingsRepository {
        private val settings = MutableStateFlow(UserSettings(reminderLeadMinutes = initialLeadMinutes))
        private val summary = MutableStateFlow(
            SyncSummary(
                pendingCount = 0,
                lastSyncTimestamp = 0L,
                isCloudConfigured = false,
                isOnline = false
            )
        )

        override fun observeSettings(): Flow<UserSettings> = settings.asStateFlow()
        override fun observeSyncSummary(): Flow<SyncSummary> = summary.asStateFlow()
        override suspend fun updateInstitutionName(name: String) = Unit
        override suspend fun updateThemeMode(mode: ThemeMode) = Unit
        override suspend fun updateReminderLeadMinutes(minutes: Int) {
            settings.value = settings.value.copy(reminderLeadMinutes = minutes)
        }
        override suspend fun triggerManualSync(): SyncOutcome = SyncOutcome.LocalOnly(0)
    }

    @Test
    fun `ReminderTimeCalculator computes trigger timestamp and guards past delays`() {
        val date = LocalDate.of(2026, 12, 10)
        val epochDay = date.toEpochDay()
        val timeMinutes = 14 * 60 + 30 // 14:30
        val expectedTarget = ZonedDateTime.of(date, LocalTime.of(14, 30), ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val computedTarget = ReminderTimeCalculator.toTargetEpochMillis(epochDay, timeMinutes, ZoneOffset.UTC)
        assertEquals(expectedTarget, computedTarget)

        val trigger60 = ReminderTimeCalculator.calculateTriggerAtMillis(computedTarget, leadTimeMinutes = 60)
        assertEquals(expectedTarget - 3_600_000L, trigger60)

        val triggerZero = ReminderTimeCalculator.calculateTriggerAtMillis(computedTarget, leadTimeMinutes = 0)
        assertEquals(expectedTarget, triggerZero)

        val triggerNegative = ReminderTimeCalculator.calculateTriggerAtMillis(computedTarget, leadTimeMinutes = -15)
        assertEquals(expectedTarget, triggerNegative)

        assertEquals(60_000L, ReminderTimeCalculator.computeDelayMillis(trigger60, trigger60 - 60_000L))
        assertNull(ReminderTimeCalculator.computeDelayMillis(trigger60, trigger60))
        assertNull(ReminderTimeCalculator.computeDelayMillis(trigger60, trigger60 + 1L))
        assertEquals("14:30", ReminderTimeCalculator.formatMinutesAsTime(timeMinutes))
    }

    @Test
    fun `ReminderHookImpl schedules exams and tasks using lead time and handles past override completion and delete`() =
        runTest {
            val zone = ZoneOffset.UTC
            val nowDate = LocalDate.of(2026, 12, 10)
            val nowMillis = ZonedDateTime.of(nowDate, LocalTime.of(10, 0), zone).toInstant().toEpochMilli()

            val scheduler = FakeReminderScheduler()
            val settingsRepo = FakeSettingsRepository(initialLeadMinutes = 60)
            val hook = ReminderHookImpl(
                settingsRepository = settingsRepo,
                reminderScheduler = scheduler,
                zoneId = zone,
                clock = { nowMillis }
            )

            // 1. Future exam at 14:00 -> trigger at 13:00
            val futureExam = Exam(
                id = "ex-1",
                subjectName = "Redes de Computadoras",
                examDateEpochDay = nowDate.toEpochDay(),
                examTimeMinutes = 14 * 60,
                classroom = "B-204",
                topics = "TCP/IP"
            )
            hook.onExamUpserted(futureExam)
            assertEquals(1, scheduler.scheduled.size)
            val scheduledExam = scheduler.scheduled.last()
            assertEquals("exam_ex-1", scheduledExam.itemId)
            assertTrue(scheduledExam.title.contains("Redes de Computadoras"))
            assertTrue(scheduledExam.body.contains("B-204"))
            val expectedExamTrigger = ZonedDateTime.of(nowDate, LocalTime.of(13, 0), zone).toInstant().toEpochMilli()
            assertEquals(expectedExamTrigger, scheduledExam.triggerAtMillis)

            // 2. Exam in lead window (10:30 with 60m lead -> 09:30 <= 10:00) -> cancelled, not scheduled
            val tooCloseExam = futureExam.copy(id = "ex-2", examTimeMinutes = 10 * 60 + 30)
            hook.onExamUpserted(tooCloseExam)
            assertEquals(1, scheduler.scheduled.size)
            assertTrue(scheduler.cancelled.contains("exam_ex-2"))

            // 3. Explicit reminderScheduledAt override (> 0L) and disable (<= 0L)
            val explicitFuture = nowMillis + 7_200_000L
            hook.onExamUpserted(futureExam.copy(id = "ex-3", reminderScheduledAt = explicitFuture))
            assertEquals(explicitFuture, scheduler.scheduled.last().triggerAtMillis)

            hook.onExamUpserted(futureExam.copy(id = "ex-3", reminderScheduledAt = 0L))
            assertTrue(scheduler.cancelled.contains("exam_ex-3"))

            // 4. Exam deletion cancels
            hook.onExamDeleted("ex-1")
            assertTrue(scheduler.cancelled.contains("exam_ex-1"))

            // 5. Incomplete future task at 16:00 with 30m lead -> trigger at 15:30
            settingsRepo.updateReminderLeadMinutes(30)
            val task = StudyTask(
                id = "tk-1",
                title = "Práctica 4",
                description = "Subredes",
                subjectName = "Redes",
                dueDateEpochDay = nowDate.toEpochDay(),
                dueTimeMinutes = 16 * 60,
                priority = TaskPriority.HIGH,
                isCompleted = false
            )
            hook.onTaskUpserted(task)
            val scheduledTask = scheduler.scheduled.last()
            assertEquals("task_tk-1", scheduledTask.itemId)
            val expectedTaskTrigger = ZonedDateTime.of(nowDate, LocalTime.of(15, 30), zone).toInstant().toEpochMilli()
            assertEquals(expectedTaskTrigger, scheduledTask.triggerAtMillis)

            // 6. Completed task cancels instead of scheduling
            val countBeforeCompleted = scheduler.scheduled.size
            hook.onTaskUpserted(task.copy(isCompleted = true))
            assertEquals(countBeforeCompleted, scheduler.scheduled.size)
            assertTrue(scheduler.cancelled.contains("task_tk-1"))

            // 7. Task deletion cancels
            hook.onTaskDeleted("tk-2")
            assertTrue(scheduler.cancelled.contains("task_tk-2"))

            // 8. Scheduler exception does not propagate out of ReminderHookImpl
            scheduler.failOnSchedule = true
            hook.onExamUpserted(futureExam.copy(id = "ex-safe"))
        }

    @Test
    fun `ReminderWorker validates inputData posts notification once and deduplicates repeat delivery`() =
        runTest {
            val context = mockk<Context>(relaxed = true)
            val posted = mutableListOf<Triple<Int, String, String>>()
            val notificationHelper = NotificationHelper(
                context = context,
                sdkIntProvider = { 33 },
                permissionChecker = { true },
                channelCreator = {},
                notificationPoster = { id, title, body, _ ->
                    posted += Triple(id, title, body)
                }
            )
            val scheduler = FakeReminderScheduler()
            val tracker = ReminderDeliveryTracker(ReminderDeliveryTracker.InMemoryDeliveryStore())

            // 1. Missing inputData -> Result.failure()
            val emptyParams = mockk<WorkerParameters>(relaxed = true) {
                every { inputData } returns Data.EMPTY
            }
            val emptyResult = ReminderWorker(context, emptyParams, notificationHelper, scheduler, tracker).doWork()
            assertEquals(ListenableWorker.Result.failure(), emptyResult)
            assertTrue(posted.isEmpty())

            // 2. Valid inputData -> posts once, marks delivered, returns Result.success()
            val triggerAt = 1_796_900_000_000L
            val validData = Data.Builder()
                .putString(ReminderWorker.KEY_ITEM_ID, "exam_10")
                .putString(ReminderWorker.KEY_TITLE, "Examen próximo: Cálculo")
                .putString(ReminderWorker.KEY_BODY, "Salón A-101 • 12:00 hrs")
                .putLong(ReminderWorker.KEY_TRIGGER_AT, triggerAt)
                .build()
            val validParams = mockk<WorkerParameters>(relaxed = true) {
                every { inputData } returns validData
            }
            val firstRun = ReminderWorker(context, validParams, notificationHelper, scheduler, tracker).doWork()
            assertEquals(ListenableWorker.Result.success(), firstRun)
            assertEquals(1, posted.size)
            assertTrue(tracker.wasDelivered("exam_10", triggerAt))

            // 3. Duplicate run for same (itemId, triggerAt) -> skipped, still Result.success()
            val secondRun = ReminderWorker(context, validParams, notificationHelper, scheduler, tracker).doWork()
            assertEquals(ListenableWorker.Result.success(), secondRun)
            assertEquals(1, posted.size)

            // 4. Clearing delivery allows future reschedule
            tracker.clear("exam_10")
            assertFalse(tracker.wasDelivered("exam_10", triggerAt))
        }
}
