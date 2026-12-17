package com.opalfocus.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.opalfocus.app.MainActivity
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.model.FocusSession

/**
 * Zero-wake foreground notification service:
 * Uses Android's native countdown chronometer (`setUsesChronometer` + `setChronometerCountDown`)
 * so Android SystemUI renders the live timer with ZERO periodic CPU wakeups or polling loops.
 */
class FocusTimerService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching { startForeground(NOTIFICATION_ID, buildFallbackNotification()) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val app = applicationContext as OpalFocusApp
        val session = app.repository.activeSession.value
        if (session == null || !session.isActive || session.endTimeMillis <= System.currentTimeMillis()) {
            runCatching { startForeground(NOTIFICATION_ID, buildFallbackNotification()) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        runCatching { startForeground(NOTIFICATION_ID, buildNotification(session)) }
        return START_STICKY
    }

    private fun buildFallbackNotification(): Notification =
        NotificationCompat.Builder(this, OpalFocusApp.FOCUS_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Focus Flow")
            .setSilent(true)
            .build()

    private fun buildNotification(session: FocusSession): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, OpalFocusApp.FOCUS_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("${session.name} • ${session.difficulty.name.replace('_', ' ')}")
            .setContentText("Focus shield active")
            .setWhen(session.endTimeMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 9001
        private const val COMPLETED_NOTIFICATION_ID = 9002
        private const val ACTION_STOP = "com.opalfocus.app.STOP_TIMER"

        fun start(context: Context, session: FocusSession) {
            if (!session.isActive) return
            val intent = Intent(context, FocusTimerService::class.java)
            runCatching { context.startForegroundService(intent) }
        }

        fun stop(context: Context) {
            runCatching {
                context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            }
            runCatching { context.stopService(Intent(context, FocusTimerService::class.java)) }
        }

        fun notifyCompleted(context: Context, sessionName: String, isArabic: Boolean) {
            runCatching {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                val openAppIntent = PendingIntent.getActivity(
                    context,
                    1,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val title = if (isArabic) "اكتملت جلسة التركيز • $sessionName" else "Focus Session Complete • $sessionName"
                val text = if (isArabic) "أحسنت! تم فك الحظر وحفظ دقائق التركيز." else "Great work! Apps are unblocked and focus minutes saved."
                val notif = NotificationCompat.Builder(context, OpalFocusApp.FOCUS_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setAutoCancel(true)
                    .setSilent(true)
                    .setContentIntent(openAppIntent)
                    .build()
                manager.notify(COMPLETED_NOTIFICATION_ID, notif)
            }
        }
    }
}
