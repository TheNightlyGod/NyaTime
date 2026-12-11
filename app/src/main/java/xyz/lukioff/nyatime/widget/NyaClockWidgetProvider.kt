package xyz.lukioff.nyatime.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import xyz.lukioff.nyatime.data.WidgetConfigStore
import java.util.Calendar

class NyaClockWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_CLOCK_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val ids = getActiveWidgetIds(context)
                if (ids.isNotEmpty()) {
                    updateAllWidgets(context)
                    ClockAlarmScheduler.scheduleNextMinuteTick(context)
                    ClockAlarmScheduler.ensureWatchdog(context)
                    LiveClockService.syncServiceState(context)
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val now = Calendar.getInstance()
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, widgetId, appWidgetManager, now)
        }
        ClockAlarmScheduler.scheduleNextMinuteTick(context)
        ClockAlarmScheduler.ensureWatchdog(context)
        LiveClockService.syncServiceState(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidget(context, appWidgetId, appWidgetManager)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            WidgetConfigStore.delete(context, id)
        }
        if (getActiveWidgetIds(context).isEmpty()) {
            ClockAlarmScheduler.cancelMinuteTick(context)
            ClockAlarmScheduler.cancelWatchdog(context)
        }
        LiveClockService.syncServiceState(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ClockAlarmScheduler.scheduleNextMinuteTick(context)
        ClockAlarmScheduler.ensureWatchdog(context)
        LiveClockService.syncServiceState(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        ClockAlarmScheduler.cancelMinuteTick(context)
        ClockAlarmScheduler.cancelWatchdog(context)
        LiveClockService.syncServiceState(context)
    }

    companion object {
        const val ACTION_CLOCK_TICK = "xyz.lukioff.nyatime.ACTION_CLOCK_TICK"

        fun getActiveWidgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NyaClockWidgetProvider::class.java)
            return manager.getAppWidgetIds(component)
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = getActiveWidgetIds(context)
            val now = Calendar.getInstance()
            for (id in ids) {
                updateSingleWidget(context, id, manager, now)
            }
        }

        fun updateSingleWidget(
            context: Context,
            appWidgetId: Int,
            appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context),
            calendar: Calendar = Calendar.getInstance()
        ) {
            val config = WidgetConfigStore.maybeAutoShuffle(context, appWidgetId, calendar.timeInMillis)
            val views = ClockWidgetRenderer.buildRemoteViews(context, appWidgetId, config, calendar)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
