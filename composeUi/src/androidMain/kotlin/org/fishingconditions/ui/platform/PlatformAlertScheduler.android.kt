package org.fishingconditions.ui.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.engine.LocalConditionAlert
import org.fishingconditions.domain.model.UserPreferences
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class ConditionAlertsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = GlobalContext.getOrNull()?.getOrNull<FishingRepository>()
            ?: return Result.retry()

        val triggered = runCatching {
            repository.checkFavoriteConditionAlerts(forceRefresh = true)
        }.getOrElse {
            return Result.retry()
        }

        AndroidConditionNotifier.postAlerts(applicationContext, triggered)
        return Result.success()
    }
}

object AndroidConditionNotifier {
    private const val CHANNEL_ID = "fishing_condition_alerts"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Fishing Condition Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Local alerts for favorite spots: GO daylight windows, NWS advisories, and river blowouts."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun postAlerts(context: Context, alerts: List<LocalConditionAlert>) {
        if (alerts.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launchIntent?.let { intent ->
            PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val smallIcon = context.applicationInfo.icon.takeIf { it != 0 }
            ?: android.R.drawable.ic_dialog_info

        val nm = NotificationManagerCompat.from(context)
        alerts.forEach { alert ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(smallIcon)
                .setContentTitle(alert.title)
                .setContentText(alert.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .apply {
                    if (contentIntent != null) setContentIntent(contentIntent)
                }
                .build()

            runCatching {
                nm.notify(abs(alert.alertKey.hashCode()), notification)
            }
        }
    }
}

object AndroidConditionAlertScheduler {
    private const val UNIQUE_WORK_NAME = "fishing_condition_alerts_periodic"

    fun syncSchedule(context: Context, preferences: UserPreferences) {
        val wm = WorkManager.getInstance(context)
        if (!preferences.alertsEnabled) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        AndroidConditionNotifier.ensureChannel(context)
        val intervalHours = preferences.alertCheckIntervalHours.coerceIn(1, 24).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ConditionAlertsWorker>(
            intervalHours,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

@Composable
actual fun rememberPlatformAlertController(): PlatformAlertController {
    val context = LocalContext.current
    var pendingPermissionCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingPermissionCallback?.invoke(granted)
        pendingPermissionCallback = null
    }

    return remember(context, permissionLauncher) {
        object : PlatformAlertController {
            override val supportsBackgroundNotifications: Boolean = true

            override fun syncSchedule(preferences: UserPreferences) {
                AndroidConditionAlertScheduler.syncSchedule(context, preferences)
            }

            override fun requestPermissionIfNeeded(onResult: (Boolean) -> Unit) {
                if (AndroidConditionNotifier.hasNotificationPermission(context)) {
                    onResult(true)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pendingPermissionCallback = onResult
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onResult(true)
                }
            }

            override fun postLocalAlerts(alerts: List<LocalConditionAlert>) {
                AndroidConditionNotifier.postAlerts(context, alerts)
            }
        }
    }
}
