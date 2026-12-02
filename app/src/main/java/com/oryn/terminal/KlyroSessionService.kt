package com.oryn.terminal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.oryn.terminal.diagnostics.FreezeEvents
import com.oryn.terminal.diagnostics.FreezeRecorder

/** Maintains PTYs independently of the UI task; never restarts after process death. */
class KlyroSessionService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    // Non-null only after onStartCommand has promoted this service.
    private var publishedSessionCount: Int? = null
    private val check = object : Runnable {
        override fun run() {
            if (refreshSessionNotification()) {
                handler.postDelayed(this, 60_000L)
            }
        }
    }

    private val inventoryRefresh = Runnable { refreshSessionNotification() }

    private fun scheduleInventoryRefresh() {
        if (publishedSessionCount == null) return
        handler.removeCallbacks(inventoryRefresh)
        handler.post(inventoryRefresh)
    }

    override fun onCreate() {
        super.onCreate()
        KlyroSessionRuntime.sessions.setRunningPtyInventoryListener {
            scheduleInventoryRefresh()
        }
        FreezeRecorder.serviceActive = true
        FreezeRecorder.event(FreezeEvents.Code.SERVICE_START)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Active terminal sessions",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps interactive sessions running in the background"
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
            })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val liveCount = KlyroSessionRuntime.sessions.runningPtyCount()
        if (liveCount == 0) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val notification = sessionNotification(liveCount)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        publishedSessionCount = liveCount
        handler.removeCallbacks(check)
        handler.postDelayed(check, 60_000L)
        return START_NOT_STICKY
    }

    /** Reconcile both the live inventory event and the periodic fallback. */
    private fun refreshSessionNotification(): Boolean {
        val published = publishedSessionCount ?: return false
        val liveCount = KlyroSessionRuntime.sessions.runningPtyCount()
        if (liveCount == 0) {
            stopSelf()
            return false
        }
        if (published != liveCount) {
            try {
                getSystemService(NotificationManager::class.java)
                    .notify(NOTIFICATION_ID, sessionNotification(liveCount))
                publishedSessionCount = liveCount
            } catch (denied: SecurityException) {
                android.util.Log.w("KlyroSessionService", "Cannot update session notification", denied)
            }
        }
        return true
    }

    private fun sessionNotification(sessionCount: Int): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Klyro Shell")
            .setContentText("$sessionCount active terminal session" +
                if (sessionCount == 1) "" else "s")
            .setContentIntent(openApp)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOnlyAlertOnce(true)
            .setSmallIcon(R.drawable.ic_klyro_mark_monochrome)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        publishedSessionCount = null
        KlyroSessionRuntime.sessions.setRunningPtyInventoryListener(null)
        FreezeRecorder.serviceActive = false
        FreezeRecorder.event(FreezeEvents.Code.SERVICE_STOP)
        handler.removeCallbacks(check)
        handler.removeCallbacks(inventoryRefresh)
        // The service is a notification owner, not the PTY owner. Android may
        // recreate or stop this service while the process and sessions survive.
        // Only explicit session close owns PTY termination.
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "klyro_sessions"
        private const val NOTIFICATION_ID = 1001

        fun ensureRunning(context: Context) {
            if (!KlyroSessionRuntime.sessions.hasRunningPtys()) return
            ContextCompat.startForegroundService(context.applicationContext,
                Intent(context, KlyroSessionService::class.java))
        }
        fun stopIfEmpty(context: Context) {
            if (!KlyroSessionRuntime.sessions.hasRunningPtys()) {
                context.applicationContext.stopService(
                    Intent(context, KlyroSessionService::class.java))
            }
        }
    }
}
