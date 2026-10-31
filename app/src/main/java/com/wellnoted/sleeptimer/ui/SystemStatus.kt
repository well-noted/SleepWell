package com.wellnoted.sleeptimer.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wellnoted.sleeptimer.lock.LockAccessibilityService
import com.wellnoted.sleeptimer.service.Alarms

/** Everything the app needs from the system, re-read each time the app comes back to the front. */
data class SystemStatus(
    val lockService: Boolean,
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val batteryUnrestricted: Boolean,
) {
    companion object {
        fun read(context: Context) = SystemStatus(
            lockService = LockAccessibilityService.isEnabled(context),
            notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            exactAlarms = Alarms.canScheduleExact(context),
            batteryUnrestricted = context.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(context.packageName),
        )
    }
}

@Composable
fun rememberSystemStatus(): SystemStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(SystemStatus.read(context)) }
    LifecycleResumeEffect(Unit) {
        status = SystemStatus.read(context)
        onPauseOrDispose { }
    }
    return status
}

/** Intents for the system screens where each permission is granted. */
object SystemScreens {
    private fun packageUri(context: Context) = "package:${context.packageName}".toUri()

    fun openAccessibility(context: Context) {
        val component = ComponentName(context, LockAccessibilityService::class.java).flattenToString()
        // Jumps straight to the service's own page where supported; otherwise the accessibility list.
        val details = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
            .putExtra(Intent.EXTRA_COMPONENT_NAME, component)
        launch(context, details, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openAppInfo(context: Context) {
        launch(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context)))
    }

    fun openNotifications(context: Context) {
        launch(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context)),
        )
    }

    fun openExactAlarms(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            launch(
                context,
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context)),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context)),
            )
        }
    }

    fun openBatteryOptimization(context: Context) {
        launch(
            context,
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        )
    }

    private fun launch(context: Context, vararg intents: Intent) {
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }
}
