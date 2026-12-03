package com.upigo.app.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    @Inject
    lateinit var workManager: WorkManager

    @Inject
    lateinit var deliveryTracker: ReminderDeliveryTracker

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_REMINDER) return

        val itemId = intent.getStringExtra(EXTRA_ITEM_ID)
        val title = intent.getStringExtra(EXTRA_TITLE)
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, -1L)

        if (itemId.isNullOrBlank() || title.isNullOrBlank()) return

        if (triggerAt > 0L && deliveryTracker.wasDelivered(itemId, triggerAt)) {
            return
        }

        if (triggerAt > 0L) {
            deliveryTracker.markDelivered(itemId, triggerAt)
        }

        runCatching {
            workManager.cancelUniqueWork(WorkManagerReminderScheduler.uniqueWorkName(itemId))
        }

        notificationHelper.showReminderNotification(
            itemId = itemId,
            title = title,
            body = body
        )
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.upigo.app.action.TRIGGER_REMINDER"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_TRIGGER_AT = "extra_trigger_at"
    }
}
