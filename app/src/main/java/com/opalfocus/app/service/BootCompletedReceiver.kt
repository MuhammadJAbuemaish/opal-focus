package com.opalfocus.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.opalfocus.app.OpalFocusApp

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val app = context.applicationContext as OpalFocusApp
            app.repository.refreshAll()
            val session = app.repository.activeSession.value
            if (session != null && session.isActive &&
                session.endTimeMillis > System.currentTimeMillis() &&
                app.repository.protectionConfig.value.showTimerNotification
            ) {
                FocusTimerService.start(context, session)
            }
        }
    }
}
