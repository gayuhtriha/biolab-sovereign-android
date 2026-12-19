package id.gayuh.biolab.data

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

data class PassiveAndroidTelemetry(
    val hasUsagePermission: Boolean,
    val lastNightScreenOffWib: String?,
    val dndPolicyGranted: Boolean,
    val isDndCurrentlyActive: Boolean
)

/**
 * 100% Honest Passive Android OS Sensor Bridge:
 * Never returns a fake fallback screen-off timestamp (such as "22:34") when UsageStats permission is off!
 */
object AndroidPassiveSensors {

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun readPassiveTelemetry(context: Context): PassiveAndroidTelemetry {
        val hasPerm = hasUsageStatsPermission(context)
        val screenOff = if (hasPerm) detectLastNightScreenOffWib(context) else null

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndGranted = nm?.isNotificationPolicyAccessGranted == true
        val dndActive = nm != null &&
            nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

        return PassiveAndroidTelemetry(
            hasUsagePermission = hasPerm,
            lastNightScreenOffWib = screenOff,
            dndPolicyGranted = dndGranted,
            isDndCurrentlyActive = dndActive
        )
    }

    private fun detectLastNightScreenOffWib(context: Context): String? {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val wibTz = TimeZone.getTimeZone("Asia/Jakarta")
            val cal = Calendar.getInstance(wibTz)
            val nowMs = cal.timeInMillis

            val endWindow = Calendar.getInstance(wibTz).apply {
                set(Calendar.HOUR_OF_DAY, 3)
                set(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
            }.timeInMillis.coerceAtMost(nowMs)

            val startWindow = endWindow - 8L * 3600_000L
            if (startWindow >= endWindow) return null

            val events = usm.queryEvents(startWindow, endWindow)
            val event = UsageEvents.Event()
            var lastInteractiveOffTs = 0L

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
                    event.eventType == UsageEvents.Event.KEYGUARD_SHOWN
                ) {
                    lastInteractiveOffTs = event.timeStamp
                }
            }

            if (lastInteractiveOffTs > 0L) {
                formatTimeWib(lastInteractiveOffTs)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun formatTimeWib(timestampMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(timestampMs))
    }

    fun computeHeatHrCorrectionBpm(tempCelsius: Double, relativeHumidityPct: Int): Int {
        val excessTemp = max(0.0, tempCelsius - 23.0)
        val humidityFactor = if (relativeHumidityPct >= 80) 1.25 else 1.0
        return -(excessTemp * 0.9 * humidityFactor).roundToInt()
    }
}
