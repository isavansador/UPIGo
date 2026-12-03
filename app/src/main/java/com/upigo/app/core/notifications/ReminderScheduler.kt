package com.upigo.app.core.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface ReminderScheduler {
    fun scheduleReminder(itemId: String, title: String, body: String, triggerAtMillis: Long)
    fun cancelReminder(itemId: String)
}

object ReminderTimeCalculator {

    fun toTargetEpochMillis(
        epochDay: Long,
        timeMinutes: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val clampedMinutes = timeMinutes.coerceIn(0, 1439)
        val date = LocalDate.ofEpochDay(epochDay)
        val time = LocalTime.of(clampedMinutes / 60, clampedMinutes % 60)
        return ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli()
    }

    fun calculateTriggerAtMillis(
        targetEpochMillis: Long,
        leadTimeMinutes: Int
    ): Long {
        val safeLeadMinutes = leadTimeMinutes.coerceAtLeast(0).toLong()
        return targetEpochMillis - safeLeadMinutes * 60_000L
    }

    fun computeDelayMillis(
        triggerAtMillis: Long,
        nowMillis: Long
    ): Long? {
        val delay = triggerAtMillis - nowMillis
        return if (delay > 0L) delay else null
    }

    fun formatMinutesAsTime(timeMinutes: Int): String {
        val clamped = timeMinutes.coerceIn(0, 1439)
        val hour = clamped / 60
        val minute = clamped % 60
        return "%02d:%02d".format(hour, minute)
    }

    fun formatEpochMillisAsTime(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val time = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime()
        return "%02d:%02d".format(time.hour, time.minute)
    }
}

@Singleton
class ReminderDeliveryTracker @VisibleForTesting internal constructor(
    private val store: DeliveryStore
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        SharedPrefsDeliveryStore(context)
    )

    fun markDelivered(itemId: String, triggerAtMillis: Long) {
        if (itemId.isBlank() || triggerAtMillis <= 0L) return
        store.putLong(keyFor(itemId), triggerAtMillis)
    }

    fun wasDelivered(itemId: String, triggerAtMillis: Long): Boolean {
        if (itemId.isBlank() || triggerAtMillis <= 0L) return false
        return store.getLong(keyFor(itemId)) == triggerAtMillis
    }

    fun clear(itemId: String) {
        if (itemId.isBlank()) return
        store.remove(keyFor(itemId))
    }

    private fun keyFor(itemId: String): String = "delivered_$itemId"

    interface DeliveryStore {
        fun getLong(key: String): Long
        fun putLong(key: String, value: Long)
        fun remove(key: String)
    }

    private class SharedPrefsDeliveryStore(context: Context) : DeliveryStore {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun getLong(key: String): Long = prefs.getLong(key, -1L)

        override fun putLong(key: String, value: Long) {
            prefs.edit().putLong(key, value).apply()
        }

        override fun remove(key: String) {
            prefs.edit().remove(key).apply()
        }

        private companion object {
            const val PREFS_NAME = "upigo_reminder_delivery"
        }
    }

    @VisibleForTesting
    internal class InMemoryDeliveryStore : DeliveryStore {
        private val map = mutableMapOf<String, Long>()
        override fun getLong(key: String): Long = map[key] ?: -1L
        override fun putLong(key: String, value: Long) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
    }
}

@Singleton
class WorkManagerReminderScheduler @VisibleForTesting internal constructor(
    private val context: Context,
    private val workManager: WorkManager,
    private val deliveryTracker: ReminderDeliveryTracker,
    private val alarmSetter: ((triggerAtMillis: Long, itemId: String, title: String, body: String) -> Unit)? = null,
    private val alarmCanceller: ((itemId: String) -> Unit)? = null,
    private val clock: () -> Long = System::currentTimeMillis
) : ReminderScheduler {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        workManager: WorkManager,
        deliveryTracker: ReminderDeliveryTracker
    ) : this(
        context = context,
        workManager = workManager,
        deliveryTracker = deliveryTracker,
        alarmSetter = null,
        alarmCanceller = null,
        clock = System::currentTimeMillis
    )

    override fun scheduleReminder(
        itemId: String,
        title: String,
        body: String,
        triggerAtMillis: Long
    ) {
        if (itemId.isBlank() || title.isBlank()) return

        val delayMillis = ReminderTimeCalculator.computeDelayMillis(triggerAtMillis, clock())
        if (delayMillis == null) {
            cancelReminder(itemId)
            return
        }

        deliveryTracker.clear(itemId)

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_ITEM_ID to itemId,
                    ReminderWorker.KEY_TITLE to title,
                    ReminderWorker.KEY_BODY to body,
                    ReminderWorker.KEY_TRIGGER_AT to triggerAtMillis
                )
            )
            .addTag(REMINDER_WORK_TAG)
            .build()

        runCatching {
            workManager.enqueueUniqueWork(
                uniqueWorkName(itemId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        try {
            if (alarmSetter != null) {
                alarmSetter.invoke(triggerAtMillis, itemId, title, body)
            } else {
                val alarmManager = context.getSystemService(AlarmManager::class.java)
                if (alarmManager != null) {
                    val pendingIntent = buildAlarmPendingIntent(
                        itemId = itemId,
                        title = title,
                        body = body,
                        triggerAtMillis = triggerAtMillis,
                        flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    if (pendingIntent != null) {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            // WorkManager backup remains scheduled even if AlarmManager rejects scheduling.
        } catch (_: RuntimeException) {
            // Defensive catch against OEM AlarmManager limits.
        }
    }

    override fun cancelReminder(itemId: String) {
        if (itemId.isBlank()) return
        runCatching {
            workManager.cancelUniqueWork(uniqueWorkName(itemId))
        }
        cancelAlarmOnly(itemId)
        deliveryTracker.clear(itemId)
    }

    fun cancelAlarmOnly(itemId: String) {
        if (itemId.isBlank()) return
        try {
            if (alarmCanceller != null) {
                alarmCanceller.invoke(itemId)
            } else {
                val alarmManager = context.getSystemService(AlarmManager::class.java)
                val existing = buildAlarmPendingIntent(
                    itemId = itemId,
                    title = "",
                    body = "",
                    triggerAtMillis = 0L,
                    flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (existing != null) {
                    alarmManager?.cancel(existing)
                    existing.cancel()
                }
            }
        } catch (_: SecurityException) {
            // Ignore safely.
        } catch (_: RuntimeException) {
            // Ignore safely.
        }
    }

    private fun buildAlarmPendingIntent(
        itemId: String,
        title: String,
        body: String,
        triggerAtMillis: Long,
        flags: Int
    ): PendingIntent? {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_TRIGGER_REMINDER
            data = Uri.fromParts(URI_SCHEME, URI_SSP_PREFIX, itemId)
            putExtra(ReminderAlarmReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title)
            putExtra(ReminderAlarmReceiver.EXTRA_BODY, body)
            putExtra(ReminderAlarmReceiver.EXTRA_TRIGGER_AT, triggerAtMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            itemId.hashCode(),
            intent,
            flags
        )
    }

    companion object {
        const val REMINDER_WORK_TAG = "upigo_reminder_work"
        private const val URI_SCHEME = "upigo"
        private const val URI_SSP_PREFIX = "reminder"

        fun uniqueWorkName(itemId: String): String = "upigo_reminder_$itemId"
    }
}
