package com.upigo.app.core.hardware

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import com.upigo.app.core.notifications.NotificationHelper
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionAndNotificationSafetyTest {

    @Test
    fun `PermissionUtils handles API 26-32 vs 33+ and all 4 permission states without SecurityException`() {
        val context = mockk<Context>(relaxed = true)
        val activity = mockk<Activity>(relaxed = true)

        assertFalse(PermissionUtils.requiresNotificationPermission(26))
        assertFalse(PermissionUtils.requiresNotificationPermission(32))
        assertTrue(PermissionUtils.requiresNotificationPermission(33))
        assertTrue(PermissionUtils.requiresNotificationPermission(35))

        // API 32 does not require POST_NOTIFICATIONS runtime permission
        assertTrue(
            PermissionUtils.isNotificationPermissionGranted(
                context = context,
                sdkInt = 32,
                permissionChecker = { _, _ -> false }
            )
        )
        // API 33 checks runtime permission safely
        assertFalse(
            PermissionUtils.isNotificationPermissionGranted(
                context = context,
                sdkInt = 33,
                permissionChecker = { _, _ -> false }
            )
        )
        assertTrue(
            PermissionUtils.isNotificationPermissionGranted(
                context = context,
                sdkInt = 33,
                permissionChecker = { _, _ -> true }
            )
        )

        // Throwing SecurityException inside checker returns false cleanly
        assertFalse(
            PermissionUtils.isCameraPermissionGranted(
                context = context,
                permissionChecker = { _, _ -> throw SecurityException("denied") }
            )
        )

        // All 4 PermissionState branches
        assertEquals(
            PermissionState.GRANTED,
            PermissionUtils.resolvePermissionState(
                isGranted = true,
                hasRequestedBefore = true,
                shouldShowRationale = false
            )
        )
        assertEquals(
            PermissionState.RATIONALE_REQUIRED,
            PermissionUtils.resolvePermissionState(
                isGranted = false,
                hasRequestedBefore = true,
                shouldShowRationale = true
            )
        )
        assertEquals(
            PermissionState.PERMANENTLY_DENIED,
            PermissionUtils.resolvePermissionState(
                isGranted = false,
                hasRequestedBefore = true,
                shouldShowRationale = false
            )
        )
        assertEquals(
            PermissionState.NOT_REQUESTED,
            PermissionUtils.resolvePermissionState(
                isGranted = false,
                hasRequestedBefore = false,
                shouldShowRationale = false
            )
        )

        // Notification state resolves GRANTED on API 32, PERMANENTLY_DENIED on API 33 when denied twice
        assertEquals(
            PermissionState.GRANTED,
            PermissionUtils.resolveNotificationPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true,
                sdkInt = 32,
                permissionChecker = { _, _ -> false },
                rationaleChecker = { _, _ -> false }
            )
        )
        assertEquals(
            PermissionState.PERMANENTLY_DENIED,
            PermissionUtils.resolveNotificationPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true,
                sdkInt = 33,
                permissionChecker = { _, _ -> false },
                rationaleChecker = { _, _ -> false }
            )
        )

        // Safe execution guard never leaks SecurityException
        var executed = false
        val deniedResult = PermissionUtils.runSafelyWithPermission(
            hasPermission = false,
            permissionName = "CAMERA"
        ) {
            executed = true
            "camera-ready"
        }
        assertFalse(executed)
        assertTrue(deniedResult.isFailure)
        assertTrue(deniedResult.exceptionOrNull() is SecurityException)

        val runtimeSecurityResult = PermissionUtils.runSafelyWithPermission(hasPermission = true) {
            throw SecurityException("Revoked mid-call")
        }
        assertTrue(runtimeSecurityResult.isFailure)
        assertTrue(runtimeSecurityResult.exceptionOrNull() is SecurityException)

        // openAppSettings safely catches ActivityNotFoundException/RuntimeException
        every { context.packageName } returns "com.upigo.app"
        every { context.startActivity(any<Intent>()) } throws RuntimeException("No activity")
        assertFalse(PermissionUtils.openAppSettings(context))
    }

    @Test
    fun `NotificationHelper returns false without throwing when permission denied or SecurityException occurs`() {
        val context = mockk<Context>(relaxed = true)
        var postCount = 0

        // 1. API 33+ with denied POST_NOTIFICATIONS -> never posts, returns false
        val deniedHelper = NotificationHelper(
            context = context,
            sdkIntProvider = { 33 },
            permissionChecker = { false },
            channelCreator = {},
            notificationPoster = { _, _, _, _ -> postCount++ }
        )
        assertFalse(deniedHelper.hasPostNotificationsPermission())
        assertFalse(deniedHelper.showReminderNotification("exam_1", "Examen", "Salón 101"))
        assertEquals(0, postCount)

        // 2. Permission granted, but OS throws SecurityException on notify() -> caught cleanly
        val throwingHelper = NotificationHelper(
            context = context,
            sdkIntProvider = { 33 },
            permissionChecker = { true },
            channelCreator = {},
            notificationPoster = { _, _, _, _ ->
                throw SecurityException("POST_NOTIFICATIONS revoked")
            }
        )
        assertTrue(throwingHelper.hasPostNotificationsPermission())
        assertFalse(throwingHelper.showReminderNotification("exam_1", "Examen", "Salón 101"))

        // 3. API 28 (pre-Tiramisu) -> permission granted automatically and posts notification
        var postedId = 0
        var postedTitle = ""
        val legacyGrantedHelper = NotificationHelper(
            context = context,
            sdkIntProvider = { 28 },
            permissionChecker = { false },
            channelCreator = {},
            notificationPoster = { id, title, _, _ ->
                postCount++
                postedId = id
                postedTitle = title
            }
        )
        assertTrue(legacyGrantedHelper.hasPostNotificationsPermission())
        assertTrue(legacyGrantedHelper.showReminderNotification("task_9", "Tarea urgente", "Entrega hoy"))
        assertEquals(1, postCount)
        assertEquals("task_9".hashCode(), postedId)
        assertEquals("Tarea urgente", postedTitle)

        // 4. Blank itemId or title is safely ignored
        assertFalse(legacyGrantedHelper.showReminderNotification("", "Title", "Body"))
        assertFalse(legacyGrantedHelper.showReminderNotification("task_9", "   ", "Body"))
        assertEquals(1, postCount)
    }

    @Test
    fun `PermissionUtils resolves media image permissions for API 32, 33, and 34+ safely`() {
        val context = mockk<Context>(relaxed = true)
        val activity = mockk<Activity>(relaxed = true)

        assertEquals(Manifest.permission.READ_EXTERNAL_STORAGE, PermissionUtils.mediaImagesPermission(32))
        assertEquals(Manifest.permission.READ_MEDIA_IMAGES, PermissionUtils.mediaImagesPermission(33))
        assertEquals(Manifest.permission.READ_MEDIA_IMAGES, PermissionUtils.mediaImagesPermission(34))

        assertTrue(
            PermissionUtils.isMediaImagesPermissionGranted(
                context = context,
                sdkInt = 34,
                permissionChecker = { _, perm -> perm == Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED }
            )
        )
        assertFalse(
            PermissionUtils.isMediaImagesPermissionGranted(
                context = context,
                sdkInt = 33,
                permissionChecker = { _, _ -> throw SecurityException("blocked") }
            )
        )
        assertEquals(
            PermissionState.NOT_REQUESTED,
            PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = false,
                sdkInt = 33,
                permissionChecker = { _, _ -> false },
                rationaleChecker = { _, _ -> false }
            )
        )
        assertEquals(
            PermissionState.RATIONALE_REQUIRED,
            PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true,
                sdkInt = 33,
                permissionChecker = { _, _ -> false },
                rationaleChecker = { _, _ -> true }
            )
        )
        assertEquals(
            PermissionState.PERMANENTLY_DENIED,
            PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true,
                sdkInt = 32,
                permissionChecker = { _, _ -> false },
                rationaleChecker = { _, _ -> false }
            )
        )
    }
}
