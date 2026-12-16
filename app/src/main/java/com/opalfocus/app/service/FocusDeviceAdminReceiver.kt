package com.opalfocus.app.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.engine.RuleEvaluator

class FocusDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val app = context.applicationContext as OpalFocusApp
        val repo = app.repository
        val now = System.currentTimeMillis()
        val hasStrict = RuleEvaluator.hasActiveStrictLock(
            nowMillis = now,
            activeSession = repo.activeSession.value,
            schedules = repo.schedules.value
        )
        return if (hasStrict || repo.protectionConfig.value.antiUninstallAlwaysOn) {
            "Focus Flow Deep Protection is active! Turning off Device Admin weakens your focus commitment."
        } else {
            "Disable Focus Flow Device Admin protection?"
        }
    }
}
