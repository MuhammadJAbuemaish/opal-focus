package com.opalfocus.app.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Guards system Settings & Package Installer screens against tampering or impulsive uninstallation
 * during active rules / Deep Focus / Anti-Uninstall mode.
 *
 * Uses bounded traversal (max 90 nodes) ONLY when entering known Settings/Installer packages.
 */
object SettingsGuard {

    val MONITORED_PACKAGES = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.securitycenter",
        "com.miui.packageinstaller",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.samsung.android.lool"
    )

    private val SELF_IDENTIFIERS = listOf("focus flow", "focusflow", "opalfocus", "opal focus", "com.opalfocus.app")

    private val DANGEROUS_APP_ACTIONS = listOf(
        "uninstall",
        "force stop",
        "deactivate",
        "remove",
        "disable",
        "device admin",
        "accessibility",
        "إلغاء التثبيت",
        "ازالة",
        "إزالة",
        "إيقاف إجباري",
        "ايقاف اجباري",
        "إلغاء التنشيط",
        "مسؤول الجهاز",
        "مشرفو الجهاز",
        "إمكانية الوصول",
        "تسهيل الاستخدام"
    )

    private val DATE_TIME_MARKERS = listOf(
        "date & time",
        "date and time",
        "set time",
        "set date",
        "automatic date",
        "التاريخ والوقت",
        "تعيين الوقت",
        "تعيين التاريخ",
        "الوقت التلقائي"
    )

    data class GuardMatch(
        val blocked: Boolean,
        val reason: String = ""
    )

    fun extractWindowTokens(rootNode: AccessibilityNodeInfo?): List<String> {
        if (rootNode == null) return emptyList()
        val tokens = ArrayList<String>(48)
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(rootNode)
        var visited = 0

        while (stack.isNotEmpty() && visited < MAX_INSPECTED_NODES) {
            val node = stack.removeLast()
            visited++
            node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { tokens.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { tokens.add(it) }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                stack.addLast(child)
            }
        }
        return tokens
    }

    /**
     * Pure evaluator suitable for unit testing without Android framework AccessibilityNodeInfo.
     */
    fun inspectTokens(
        packageName: String,
        tokens: List<String>,
        protectUninstall: Boolean,
        protectClock: Boolean
    ): GuardMatch {
        if (packageName !in MONITORED_PACKAGES || tokens.isEmpty()) {
            return GuardMatch(false)
        }

        val combinedLower = tokens.joinToString(" | ").lowercase()

        if (protectUninstall) {
            val mentionsSelf = SELF_IDENTIFIERS.any { it in combinedLower }
            val mentionsDangerousAction = DANGEROUS_APP_ACTIONS.any { it in combinedLower }
            val isInstaller = "packageinstaller" in packageName

            if (mentionsSelf && (mentionsDangerousAction || isInstaller)) {
                return GuardMatch(
                    blocked = true,
                    reason = "Anti-Uninstall & Settings Guard is protecting Focus Flow."
                )
            }
        }

        if (protectClock) {
            val isDateTimeScreen = DATE_TIME_MARKERS.any { it in combinedLower }
            if (isDateTimeScreen) {
                return GuardMatch(
                    blocked = true,
                    reason = "Date & Time settings are locked during Deep Focus to prevent bypassing timers."
                )
            }
        }

        return GuardMatch(false)
    }

    private const val MAX_INSPECTED_NODES = 90
}
