package com.opalfocus.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.opalfocus.app.data.db.OpalDatabaseHelper
import com.opalfocus.app.data.repository.FocusRepository
import com.opalfocus.app.data.usage.UsageStatsHelper

class OpalFocusApp : Application() {

    lateinit var repository: FocusRepository
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val db = OpalDatabaseHelper(this)
        val usageHelper = UsageStatsHelper(this)
        repository = FocusRepository(this, db, usageHelper)
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            FOCUS_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val FOCUS_CHANNEL_ID = "opal_focus_session_channel"
    }
}
