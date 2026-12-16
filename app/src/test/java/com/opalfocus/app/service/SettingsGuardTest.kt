package com.opalfocus.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsGuardTest {

    @Test
    fun `blocks uninstalling OpalFocus in package installer and MIUI security center`() {
        val enMatch = SettingsGuard.inspectTokens(
            packageName = "com.google.android.packageinstaller",
            tokens = listOf("OpalFocus", "Do you want to uninstall this app?", "Uninstall"),
            protectUninstall = true,
            protectClock = false
        )
        assertTrue(enMatch.blocked)

        val miuiMatch = SettingsGuard.inspectTokens(
            packageName = "com.miui.securitycenter",
            tokens = listOf("OpalFocus", "إيقاف إجباري", "إلغاء التثبيت"),
            protectUninstall = true,
            protectClock = false
        )
        assertTrue(miuiMatch.blocked)

        val miuiInstaller = SettingsGuard.inspectTokens(
            packageName = "com.miui.packageinstaller",
            tokens = listOf("OpalFocus", "Uninstall"),
            protectUninstall = true,
            protectClock = false
        )
        assertTrue(miuiInstaller.blocked)
    }

    @Test
    fun `allows normal MIUI security center and uninstalling unrelated apps`() {
        val unrelated = SettingsGuard.inspectTokens(
            packageName = "com.google.android.packageinstaller",
            tokens = listOf("Calculator", "Do you want to uninstall this app?", "Uninstall"),
            protectUninstall = true,
            protectClock = false
        )
        assertFalse(unrelated.blocked)

        val miuiCleaner = SettingsGuard.inspectTokens(
            packageName = "com.miui.securitycenter",
            tokens = listOf("Cleaner", "Battery & performance", "Security scan"),
            protectUninstall = true,
            protectClock = false
        )
        assertFalse(miuiCleaner.blocked)
    }

    @Test
    fun `allows settings when protectUninstall and protectClock are false`() {
        val idleSettings = SettingsGuard.inspectTokens(
            packageName = "com.android.settings",
            tokens = listOf("OpalFocus", "App info", "Uninstall", "Force stop"),
            protectUninstall = false,
            protectClock = false
        )
        assertFalse(idleSettings.blocked)
    }

    @Test
    fun `blocks date and time settings during Deep Focus clock lock`() {
        val clockMatch = SettingsGuard.inspectTokens(
            packageName = "com.android.settings",
            tokens = listOf("Date & time", "Automatic date and time", "Set time"),
            protectUninstall = false,
            protectClock = true
        )
        assertTrue(clockMatch.blocked)

        val clockArMatch = SettingsGuard.inspectTokens(
            packageName = "com.android.settings",
            tokens = listOf("التاريخ والوقت", "تعيين الوقت"),
            protectUninstall = false,
            protectClock = true
        )
        assertTrue(clockArMatch.blocked)
    }
}
