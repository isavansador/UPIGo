package com.upigo.app.core.notifications

import androidx.annotation.VisibleForTesting
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.repository.ReminderHook
import com.upigo.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderHookImpl @VisibleForTesting internal constructor(
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis
) : ReminderHook {

    @Inject
    constructor(
        settingsRepository: SettingsRepository,
        reminderScheduler: ReminderScheduler
    ) : this(
        settingsRepository = settingsRepository,
        reminderScheduler = reminderScheduler,
        zoneId = ZoneId.systemDefault(),
        clock = System::currentTimeMillis
    )

    override suspend fun onExamUpserted(exam: Exam) {
        val key = examKey(exam.id)
        try {
            val explicit = exam.reminderScheduledAt
            val triggerAtMillis = if (explicit != null) {
                if (explicit <= 0L) {
                    reminderScheduler.cancelReminder(key)
                    return
                }
                explicit
            } else {
                val leadMinutes = settingsRepository.observeSettings().first().reminderLeadMinutes
                val targetMillis = ReminderTimeCalculator.toTargetEpochMillis(
                    epochDay = exam.examDateEpochDay,
                    timeMinutes = exam.examTimeMinutes,
                    zoneId = zoneId
                )
                ReminderTimeCalculator.calculateTriggerAtMillis(targetMillis, leadMinutes)
            }

            if (triggerAtMillis <= clock()) {
                reminderScheduler.cancelReminder(key)
                return
            }

            val timeText = ReminderTimeCalculator.formatMinutesAsTime(exam.examTimeMinutes)
            val body = if (exam.classroom.isNotBlank()) {
                "Salón ${exam.classroom.trim()} • $timeText hrs"
            } else {
                "Programado a las $timeText hrs"
            }

            reminderScheduler.scheduleReminder(
                itemId = key,
                title = "Examen próximo: ${exam.subjectName}",
                body = body,
                triggerAtMillis = triggerAtMillis
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Keep Room write path resilient even if platform scheduling fails.
        }
    }

    override suspend fun onExamDeleted(examId: String) {
        try {
            reminderScheduler.cancelReminder(examKey(examId))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Safe no-op on cancellation error.
        }
    }

    override suspend fun onTaskUpserted(task: StudyTask) {
        val key = taskKey(task.id)
        try {
            if (task.isCompleted) {
                reminderScheduler.cancelReminder(key)
                return
            }

            val explicit = task.reminderScheduledAt
            val triggerAtMillis = if (explicit != null) {
                if (explicit <= 0L) {
                    reminderScheduler.cancelReminder(key)
                    return
                }
                explicit
            } else {
                val leadMinutes = settingsRepository.observeSettings().first().reminderLeadMinutes
                val targetMillis = ReminderTimeCalculator.toTargetEpochMillis(
                    epochDay = task.dueDateEpochDay,
                    timeMinutes = task.dueTimeMinutes,
                    zoneId = zoneId
                )
                ReminderTimeCalculator.calculateTriggerAtMillis(targetMillis, leadMinutes)
            }

            if (triggerAtMillis <= clock()) {
                reminderScheduler.cancelReminder(key)
                return
            }

            val timeText = ReminderTimeCalculator.formatMinutesAsTime(task.dueTimeMinutes)
            val body = if (task.subjectName.isNotBlank()) {
                "${task.subjectName.trim()} • Entrega $timeText hrs"
            } else {
                "Entrega programada a las $timeText hrs"
            }

            reminderScheduler.scheduleReminder(
                itemId = key,
                title = "Tarea pendiente: ${task.title}",
                body = body,
                triggerAtMillis = triggerAtMillis
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Keep Room write path resilient even if platform scheduling fails.
        }
    }

    override suspend fun onTaskDeleted(taskId: String) {
        try {
            reminderScheduler.cancelReminder(taskKey(taskId))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Safe no-op on cancellation error.
        }
    }

    companion object {
        fun examKey(examId: String): String = "exam_$examId"
        fun taskKey(taskId: String): String = "task_$taskId"
    }
}
