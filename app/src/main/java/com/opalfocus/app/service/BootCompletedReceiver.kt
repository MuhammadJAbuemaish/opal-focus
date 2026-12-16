package com.opalfocus.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.opalfocus.app.OpalFocusApp

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            // Do not touch credential-encrypted SQLite DB during Direct Boot before user unlock.
            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            if (userManager != null && !userManager.isUserUnlocked) return

            runCatching {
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
}
