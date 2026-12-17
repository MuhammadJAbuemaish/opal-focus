package com.opalfocus.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.opalfocus.app.OpalFocusApp
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLanguage
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.AppUsageSummary
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.InstalledAppInfo
import com.opalfocus.app.domain.model.ProtectionConfig
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.service.PermissionHelper
import com.opalfocus.app.service.PermissionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OpalViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OpalFocusApp
    val repo = app.repository

    val activeSession = repo.activeSession
    val schedules = repo.schedules
    val appLimits = repo.appLimits
    val savedSessionRules = repo.savedSessionRules
    val appGroups = repo.appGroups
    val todayStats = repo.todayStats
    val weeklyStats = repo.weeklyStats
    val protectionConfig = repo.protectionConfig
    val totalGems = repo.totalGems
    val totalFocusMinutes = repo.totalFocusMinutes
    val currentStreak = repo.currentStreak
    val appLanguage = repo.appLanguage
    val onboardingCompleted = repo.onboardingCompleted
    val userName = repo.userName
    val revealedMilestones = repo.revealedMilestones
    val activeThemeStoneId = repo.activeThemeStoneId
    val accessibilityLiveConnected = com.opalfocus.app.service.ServiceStatusMonitor.isLiveConnected

    private val _permissionStatus = MutableStateFlow(PermissionHelper.getStatus(app))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _topUsedApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    val topUsedApps: StateFlow<List<AppUsageSummary>> = _topUsedApps.asStateFlow()

    private val _todayScreenTimeMinutes = MutableStateFlow(0)
    val todayScreenTimeMinutes: StateFlow<Int> = _todayScreenTimeMinutes.asStateFlow()

    init {
        refreshPermissionsAndUsage()
        loadInstalledApps()
    }

    fun refreshPermissionsAndUsage() {
        _permissionStatus.value = PermissionHelper.getStatus(app)
        viewModelScope.launch(Dispatchers.IO) {
            repo.checkAndExpireSessionIfNeeded()
            repo.usageHelper.invalidateCache()
            _todayScreenTimeMinutes.value = repo.usageHelper.getTodayTotalScreenTimeMinutes()
            _topUsedApps.value = repo.usageHelper.getTodayTopApps(15)
            _installedApps.value = repo.usageHelper.getInstalledLaunchableApps()
            repo.refreshStats()
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = repo.usageHelper.getInstalledLaunchableApps()
        }
    }

    fun startSession(
        name: String,
        durationMinutes: Int,
        blockMode: BlockMode,
        packages: Set<String>,
        difficulty: DifficultyLevel,
        targetDomains: Set<String> = emptySet()
    ) {
        repo.startFocusSession(name, durationMinutes, blockMode, packages, difficulty, targetDomains)
    }

    fun endSessionEarly() = repo.endActiveSessionEarly()

    fun takeBreak(minutes: Int = 5) = repo.takeBreak(minutes)

    fun saveSchedule(rule: ScheduleRule) = repo.saveSchedule(rule)
    fun toggleSchedule(id: String, enabled: Boolean) = repo.toggleSchedule(id, enabled)
    fun deleteSchedule(id: String) = repo.deleteSchedule(id)

    fun saveAppLimit(limit: AppLimitRule) = repo.saveAppLimit(limit)
    fun toggleAppLimit(id: String, enabled: Boolean) = repo.toggleAppLimit(id, enabled)
    fun deleteAppLimit(id: String) = repo.deleteAppLimit(id)

    fun saveSessionRule(rule: SavedSessionRule, startImmediately: Boolean = false) =
        repo.saveSessionRule(rule, startImmediately)
    fun deleteSessionRule(id: String) = repo.deleteSessionRule(id)

    fun saveAppGroup(group: AppGroup) = repo.saveAppGroup(group)
    fun autoPopulateDistractingFromUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.autoPopulateDistractingFromUsage(force = true)
        }
    }

    fun updateProtectionConfig(config: ProtectionConfig) = repo.updateProtectionConfig(config)

    fun setLanguage(language: AppLanguage) = repo.setLanguage(language)
    fun revealMilestone(id: String) = repo.revealMilestone(id)
    fun applyMilestoneTheme(stoneId: String?) = repo.applyMilestoneTheme(stoneId)
    fun restoreMilestones(earnedIds: Set<String>) = repo.restoreMilestones(earnedIds)
    fun updateUserName(name: String) = repo.updateUserName(name)
    fun completeOnboarding(selectedApps: Set<String>?, userName: String? = null) =
        repo.completeOnboarding(selectedApps, userName)
    fun reopenOnboarding() = repo.reopenOnboarding()
}
