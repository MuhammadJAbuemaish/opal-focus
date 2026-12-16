package com.opalfocus.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.opalfocus.app.MainActivity
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.model.FocusSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Optional lightweight foreground notification service that runs ONLY while a timed FocusSession is active
 * and updates once every 30 seconds (or on completion) using minimal resources.
 */
class FocusTimerService : Service() {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var tickerJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val app = applicationContext as OpalFocusApp
        val session = app.repository.activeSession.value
        if (session == null || !session.isActive || session.endTimeMillis <= System.currentTimeMillis()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(session))
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(30_000L)
                val current = app.repository.activeSession.value
                if (current == null || !current.isActive || System.currentTimeMillis() >= current.endTimeMillis) {
                    app.repository.checkAndExpireSessionIfNeeded()
                    stopSelf()
                    break
                }
                val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(current))
            }
        }
        return START_STICKY
    }

    private fun buildNotification(session: FocusSession): Notification {
        val remainingMin = ((session.endTimeMillis - System.currentTimeMillis()) / 60_000L)
            .coerceAtLeast(0L)
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, OpalFocusApp.FOCUS_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("${session.name} • ${session.difficulty.name.replace('_', ' ')}")
            .setContentText("$remainingMin min remaining • Blocking active")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 9001
        private const val ACTION_STOP = "com.opalfocus.app.STOP_TIMER"

        fun start(context: Context, session: FocusSession) {
            if (!session.isActive) return
            val intent = Intent(context, FocusTimerService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FocusTimerService::class.java))
        }
    }
}
