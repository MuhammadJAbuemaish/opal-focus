package com.opalfocus.app.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

data class PermissionStatus(
    val usageStatsGranted: Boolean,
    val accessibilityEnabled: Boolean,
    val overlayGranted: Boolean,
    val deviceAdminActive: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val accessibilityLiveConnected: Boolean = ServiceStatusMonitor.isConnected()
) {
    val coreBlockingReady: Boolean
        get() = accessibilityEnabled && usageStatsGranted

    val allRecommendedReady: Boolean
        get() = coreBlockingReady && deviceAdminActive && batteryOptimizationIgnored
}

object PermissionHelper {

    fun getStatus(context: Context): PermissionStatus = PermissionStatus(
        usageStatsGranted = hasUsageStats(context),
        accessibilityEnabled = isAccessibilityEnabled(context),
        overlayGranted = Settings.canDrawOverlays(context),
        deviceAdminActive = isDeviceAdminActive(context),
        batteryOptimizationIgnored = isBatteryOptimizationIgnored(context),
        accessibilityLiveConnected = ServiceStatusMonitor.isConnected()
    )

    fun hasUsageStats(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val expectedComponent = ComponentName(context, FocusAccessibilityService::class.java)
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any {
            val serviceInfo = it.resolveInfo?.serviceInfo ?: return@any false
            serviceInfo.packageName == expectedComponent.packageName &&
                serviceInfo.name == expectedComponent.className
        }
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val component = ComponentName(context, FocusDeviceAdminReceiver::class.java)
        return dpm.isAdminActive(component)
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openUsageAccessSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openAccessibilitySettings(context: Context) {
        val serviceComponent = ComponentName(context, FocusAccessibilityService::class.java).flattenToString()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(":settings:fragment_args_key", serviceComponent)
            putExtra(":settings:show_fragment_args", Bundle().apply {
                putString(":settings:fragment_args_key", serviceComponent)
            })
        }
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun createDeviceAdminIntent(context: Context): Intent {
        val component = ComponentName(context, FocusDeviceAdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Enables Anti-Uninstall protection so Focus Flow cannot be removed impulsively."
            )
        }
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            openAppInfoSettings(context)
        }
    }

    /**
     * Opens OEM "Battery saver -> No restrictions" directly on Xiaomi/Redmi/POCO PowerKeeper
     * (where MIUI hides background killing switches), falling back to standard Battery/App Info.
     */
    fun openMiuiBatteryNoRestrictions(context: Context) {
        val appLabel = runCatching {
            val ai = context.applicationInfo
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault("Focus Flow")

        val powerKeeperIntent = Intent().apply {
            component = ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )
            putExtra("package_name", context.packageName)
            putExtra("package_label", appLabel)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(powerKeeperIntent)
            true
        }.getOrDefault(false)
        if (!opened) {
            requestIgnoreBatteryOptimizations(context)
        }
    }

    fun isXiaomiOrMiui(): Boolean {
        val brand = Build.MANUFACTURER.lowercase()
        return "xiaomi" in brand || "redmi" in brand || "poco" in brand
    }

    fun openMiuiAutostartSettings(context: Context) {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (resolved) return
        }
    }
}
