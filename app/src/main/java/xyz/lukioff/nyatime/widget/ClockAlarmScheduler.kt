package xyz.lukioff.nyatime.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object ClockAlarmScheduler {

    private const val ALARM_REQUEST_CODE = 7001
    private const val WATCHDOG_WORK_NAME = "nyatime_clock_watchdog"

    fun scheduleNextMinuteTick(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildTickPendingIntent(context)

        val now = System.currentTimeMillis()
        // Trigger 150ms past the exact minute boundary so Calendar reflects the new minute reliably
        val nextMinuteMillis = ((now / 60_000L) + 1L) * 60_000L + 150L

        try {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC,
                    nextMinuteMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC,
                    nextMinuteMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                nextMinuteMillis,
                pendingIntent
            )
        }
    }

    fun cancelMinuteTick(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildTickPendingIntent(context))
    }

    fun ensureWatchdog(context: Context) {
        val request = PeriodicWorkRequestBuilder<ClockWatchdogWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WATCHDOG_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelWatchdog(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WATCHDOG_WORK_NAME)
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    private fun buildTickPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context.applicationContext, NyaClockWidgetProvider::class.java).apply {
            action = NyaClockWidgetProvider.ACTION_CLOCK_TICK
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
