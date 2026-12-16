package com.opalfocus.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.ScheduleRule

class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as OpalFocusApp
        app.repository.refreshAll()
    }

    companion object {
        private const val REQUEST_CODE = 4041

        fun scheduleNextAlarm(
            context: Context,
            schedules: List<ScheduleRule>,
            activeSession: FocusSession?
        ) {
            val now = System.currentTimeMillis()
            val nextScheduleTransition = RuleEvaluator.computeNextScheduleTransitionMillis(now, schedules)
            val sessionEnd = activeSession?.takeIf { it.isActive && it.endTimeMillis > now }?.endTimeMillis

            val nextTrigger = listOfNotNull(nextScheduleTransition, sessionEnd).minOrNull()
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                Intent(context, ScheduleAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            alarmManager.cancel(pendingIntent)
            if (nextTrigger == null) return

            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            if (canExact) {
                runCatching {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent)
                }.onFailure {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent)
                }
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent)
            }
        }
    }
}
