package com.upigo.app.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.upigo.app.MainActivity
import com.upigo.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @VisibleForTesting internal constructor(
    private val context: Context,
    private val sdkIntProvider: () -> Int,
    private val permissionChecker: () -> Boolean,
    private val channelCreator: (() -> Unit)? = null,
    private val notificationPoster: ((notificationId: Int, title: String, body: String, itemId: String) -> Unit)? = null
) {

    @Inject
    constructor(
        @ApplicationContext context: Context
    ) : this(
        context = context,
        sdkIntProvider = { Build.VERSION.SDK_INT },
        permissionChecker = {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        },
        channelCreator = null,
        notificationPoster = null
    )

    fun hasPostNotificationsPermission(): Boolean {
        if (sdkIntProvider() < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        return runCatching { permissionChecker() }.getOrDefault(false)
    }

    fun ensureChannelsCreated() {
        if (channelCreator != null) {
            channelCreator.invoke()
            return
        }
        if (sdkIntProvider() >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID_REMINDERS,
                CHANNEL_NAME_REMINDERS,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC_REMINDERS
                enableVibration(true)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")
    fun showReminderNotification(
        itemId: String,
        title: String,
        body: String
    ): Boolean {
        if (itemId.isBlank() || title.isBlank()) return false
        if (!hasPostNotificationsPermission()) return false

        ensureChannelsCreated()

        val notificationId = notificationIdFor(itemId)
        return try {
            if (notificationPoster != null) {
                notificationPoster.invoke(notificationId, title, body, itemId)
            } else {
                val tapIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_REMINDER_ITEM_ID, itemId)
                }
                val tapPendingIntent = PendingIntent.getActivity(
                    context,
                    notificationId,
                    tapIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDERS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setContentIntent(tapPendingIntent)
                    .build()

                NotificationManagerCompat.from(context).notify(notificationId, notification)
            }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    internal fun notificationIdFor(itemId: String): Int = itemId.hashCode()

    companion object {
        const val CHANNEL_ID_REMINDERS = "upigo_reminders"
        const val CHANNEL_NAME_REMINDERS = "Recordatorios académicos"
        const val CHANNEL_DESC_REMINDERS = "Notificaciones anticipadas de exámenes y tareas"
        const val EXTRA_REMINDER_ITEM_ID = "extra_reminder_item_id"
    }
}
