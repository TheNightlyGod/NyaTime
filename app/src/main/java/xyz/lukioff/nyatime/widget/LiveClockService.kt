package xyz.lukioff.nyatime.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import xyz.lukioff.nyatime.MainActivity
import xyz.lukioff.nyatime.R
import xyz.lukioff.nyatime.data.WidgetConfigStore

/**
 * Lightweight screen-on Live Engine for real-time seconds (HH:MM:SS) and 0ms minute ticks.
 * Automatically pauses all ticking when the screen turns off to preserve battery.
 */
class LiveClockService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var secondTickerJob: Job? = null
    private var isScreenInteractive = true

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    NyaClockWidgetProvider.updateAllWidgets(applicationContext)
                    restartTickerIfNeeded()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopTicker()
                }
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    if (isScreenInteractive) {
                        NyaClockWidgetProvider.updateAllWidgets(applicationContext)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = pm?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!anyWidgetNeedsLiveService(applicationContext)) {
            stopSelf()
            return START_NOT_STICKY
        }
        NyaClockWidgetProvider.updateAllWidgets(applicationContext)
        restartTickerIfNeeded()
        return START_STICKY
    }

    override fun onDestroy() {
        stopTicker()
        try {
            unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun restartTickerIfNeeded() {
        stopTicker()
        if (!isScreenInteractive) return
        if (!anyWidgetShowsSeconds(applicationContext)) return

        secondTickerJob = scope.launch {
            while (isActive && isScreenInteractive) {
                val now = System.currentTimeMillis()
                val sleepMs = (1000L - (now % 1000L)).coerceIn(80L, 1000L)
                delay(sleepMs)
                if (!isActive || !isScreenInteractive) break
                val ids = NyaClockWidgetProvider.getActiveWidgetIds(applicationContext)
                if (ids.isEmpty() || !anyWidgetNeedsLiveService(applicationContext)) {
                    stopSelf()
                    break
                }
                for (id in ids) {
                    val cfg = WidgetConfigStore.load(applicationContext, id)
                    if (cfg.showSeconds) {
                        NyaClockWidgetProvider.updateSingleWidget(applicationContext, id)
                    }
                }
            }
        }
    }

    private fun stopTicker() {
        secondTickerJob?.cancel()
        secondTickerJob = null
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.service_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.service_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.service_notif_title))
            .setContentText(getString(R.string.service_notif_text))
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "nyatime_live_clock"
        private const val NOTIFICATION_ID = 4201

        fun anyWidgetNeedsLiveService(context: Context): Boolean {
            val ids = NyaClockWidgetProvider.getActiveWidgetIds(context)
            return ids.any { WidgetConfigStore.load(context, it).needsLiveService() }
        }

        fun anyWidgetShowsSeconds(context: Context): Boolean {
            val ids = NyaClockWidgetProvider.getActiveWidgetIds(context)
            return ids.any { WidgetConfigStore.load(context, it).showSeconds }
        }

        fun syncServiceState(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, LiveClockService::class.java)
            if (anyWidgetNeedsLiveService(appCtx)) {
                try {
                    ContextCompat.startForegroundService(appCtx, intent)
                } catch (_: Exception) {
                    // Android 12+ background FGS restriction fallback: AlarmManager still keeps widget ticking!
                }
            } else {
                appCtx.stopService(intent)
            }
        }
    }
}
