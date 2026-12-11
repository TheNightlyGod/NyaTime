package xyz.lukioff.nyatime.widget

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class ClockWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val ids = NyaClockWidgetProvider.getActiveWidgetIds(applicationContext)
        if (ids.isEmpty()) {
            ClockAlarmScheduler.cancelMinuteTick(applicationContext)
            LiveClockService.syncServiceState(applicationContext)
            return Result.success()
        }
        NyaClockWidgetProvider.updateAllWidgets(applicationContext)
        ClockAlarmScheduler.scheduleNextMinuteTick(applicationContext)
        LiveClockService.syncServiceState(applicationContext)
        return Result.success()
    }
}
