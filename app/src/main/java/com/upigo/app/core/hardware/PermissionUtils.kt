package com.upigo.app.core.hardware

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException

enum class PermissionState {
    GRANTED,
    RATIONALE_REQUIRED,
    PERMANENTLY_DENIED,
    NOT_REQUESTED
}

object PermissionUtils {

    fun requiresNotificationPermission(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt >= Build.VERSION_CODES.TIRAMISU

    fun mediaImagesPermission(sdkInt: Int = Build.VERSION.SDK_INT): String =
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun isMediaImagesPermissionGranted(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT,
        permissionChecker: (Context, String) -> Boolean = ::checkSelfPermissionCompat
    ): Boolean = runCatching {
        val primaryGranted = permissionChecker(context, mediaImagesPermission(sdkInt))
        val selectedGranted = sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            permissionChecker(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        primaryGranted || selectedGranted
    }.getOrDefault(false)

    fun isCameraPermissionGranted(
        context: Context,
        permissionChecker: (Context, String) -> Boolean = ::checkSelfPermissionCompat
    ): Boolean = runCatching {
        permissionChecker(context, Manifest.permission.CAMERA)
    }.getOrDefault(false)

    fun isNotificationPermissionGranted(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT,
        permissionChecker: (Context, String) -> Boolean = ::checkSelfPermissionCompat
    ): Boolean {
        if (!requiresNotificationPermission(sdkInt)) {
            return true
        }
        return runCatching {
            permissionChecker(context, Manifest.permission.POST_NOTIFICATIONS)
        }.getOrDefault(false)
    }

    fun areAppNotificationsEnabled(
        context: Context,
        enabledChecker: (Context) -> Boolean = { ctx ->
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        }
    ): Boolean = runCatching {
        enabledChecker(context)
    }.getOrDefault(false)

    fun shouldShowRationale(
        activity: Activity?,
        permission: String
    ): Boolean {
        if (activity == null) return false
        return runCatching {
            ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }.getOrDefault(false)
    }

    fun resolvePermissionState(
        isGranted: Boolean,
        hasRequestedBefore: Boolean,
        shouldShowRationale: Boolean
    ): PermissionState = when {
        isGranted -> PermissionState.GRANTED
        shouldShowRationale -> PermissionState.RATIONALE_REQUIRED
        hasRequestedBefore -> PermissionState.PERMANENTLY_DENIED
        else -> PermissionState.NOT_REQUESTED
    }

    fun resolveCameraPermissionState(
        context: Context,
        activity: Activity?,
        hasRequestedBefore: Boolean,
        permissionChecker: (Context, String) -> Boolean = ::checkSelfPermissionCompat,
        rationaleChecker: (Activity?, String) -> Boolean = ::shouldShowRationale
    ): PermissionState {
        val granted = isCameraPermissionGranted(context, permissionChecker)
        val rationale = if (granted) false else rationaleChecker(activity, Manifest.permission.CAMERA)
        return resolvePermissionState(
            isGranted = granted,
            hasRequestedBefore = hasRequestedBefore,
            shouldShowRationale = rationale
        )
    }

    fun resolveNotificationPermissionState(
        context: Context,
        activity: Activity?,
        hasRequestedBefore: Boolean,
        sdkInt: Int = Build.VERSION.SDK_INT,
        permissionChecker: (Context, String) -> Boolean = ::checkSelfPermissionCompat,
        rationaleChecker: (Activity?, String) -> Boolean = ::shouldShowRationale
    ): PermissionState {
        if (!requiresNotificationPermission(sdkInt)) {
            return PermissionState.GRANTED
        }
        val granted = isNotificationPermissionGranted(context, sdkInt, permissionChecker)
        val rationale = if (granted) false else rationaleChecker(activity, Manifest.permission.POST_NOTIFICATIONS)
        return resolvePermissionState(
            isGranted = granted,
            hasRequestedBefore = hasRequestedBefore,
            shouldShowRationale = rationale
        )
    }

    fun resolveMediaImagesPermissionState(
        context: Context,
        activity: Activity?,
        hasRequestedBefore: Boolean,
        sdkInt: Int = Build.VERSION.SDK_INT,
        permissionChecker: (Context, String) -> Boolean = ::checkSelfPermissionCompat,
        rationaleChecker: (Activity?, String) -> Boolean = ::shouldShowRationale
    ): PermissionState {
        val granted = isMediaImagesPermissionGranted(context, sdkInt, permissionChecker)
        val permission = mediaImagesPermission(sdkInt)
        val rationale = if (granted) false else rationaleChecker(activity, permission)
        return resolvePermissionState(
            isGranted = granted,
            hasRequestedBefore = hasRequestedBefore,
            shouldShowRationale = rationale
        )
    }

    fun createAppSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openAppSettings(context: Context): Boolean = runCatching {
        context.startActivity(createAppSettingsIntent(context))
        true
    }.getOrDefault(false)

    inline fun <T> runSafelyWithPermission(
        hasPermission: Boolean,
        permissionName: String = "required",
        block: () -> T
    ): Result<T> {
        if (!hasPermission) {
            return Result.failure(
                SecurityException("Permission denied: $permissionName")
            )
        }
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityException) {
            Result.failure(se)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun checkSelfPermissionCompat(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
