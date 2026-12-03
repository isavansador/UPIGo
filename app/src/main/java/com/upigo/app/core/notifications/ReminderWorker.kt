package com.upigo.app.core.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val notificationHelper: NotificationHelper,
    private val reminderScheduler: ReminderScheduler,
    private val deliveryTracker: ReminderDeliveryTracker
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val itemId = inputData.getString(KEY_ITEM_ID)
        val title = inputData.getString(KEY_TITLE)
        val body = inputData.getString(KEY_BODY).orEmpty()
        val triggerAt = inputData.getLong(KEY_TRIGGER_AT, -1L)

        if (itemId.isNullOrBlank() || title.isNullOrBlank()) {
            return Result.failure()
        }

        if (triggerAt > 0L && deliveryTracker.wasDelivered(itemId, triggerAt)) {
            return Result.success()
        }

        if (triggerAt > 0L) {
            deliveryTracker.markDelivered(itemId, triggerAt)
        }

        if (reminderScheduler is WorkManagerReminderScheduler) {
            reminderScheduler.cancelAlarmOnly(itemId)
        }

        notificationHelper.showReminderNotification(
            itemId = itemId,
            title = title,
            body = body
        )

        return Result.success()
    }

    companion object {
        const val KEY_ITEM_ID = "reminder_item_id"
        const val KEY_TITLE = "reminder_title"
        const val KEY_BODY = "reminder_body"
        const val KEY_TRIGGER_AT = "reminder_trigger_at"
    }
}
