package com.opalfocus.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsGuardTest {

    @Test
    fun `blocks uninstalling OpalFocus in package installer in English and Arabic`() {
        val enMatch = SettingsGuard.inspectTokens(
            packageName = "com.google.android.packageinstaller",
            tokens = listOf("OpalFocus", "Do you want to uninstall this app?", "Uninstall"),
            protectUninstall = true,
            protectClock = false
        )
        assertTrue(enMatch.blocked)

        val arMatch = SettingsGuard.inspectTokens(
            packageName = "com.android.settings",
            tokens = listOf("OpalFocus", "معلومات التطبيق", "إلغاء التثبيت", "إيقاف إجباري"),
            protectUninstall = true,
            protectClock = false
        )
        assertTrue(arMatch.blocked)
    }

    @Test
    fun `allows uninstalling unrelated third-party apps`() {
        val unrelated = SettingsGuard.inspectTokens(
            packageName = "com.google.android.packageinstaller",
            tokens = listOf("Calculator", "Do you want to uninstall this app?", "Uninstall"),
            protectUninstall = true,
            protectClock = false
        )
        assertFalse(unrelated.blocked)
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
