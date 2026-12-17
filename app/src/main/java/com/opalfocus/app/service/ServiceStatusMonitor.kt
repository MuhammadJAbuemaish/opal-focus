package com.opalfocus.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Live runtime heartbeat tracker for FocusAccessibilityService.
 * Distinguishes Settings.Secure flag vs an actually connected, un-killed binder service.
 */
object ServiceStatusMonitor {
    private val serviceConnected = AtomicBoolean(false)
    private val lastHeartbeatMillis = AtomicLong(0L)

    private val _isLiveConnected = MutableStateFlow(false)
    val isLiveConnected: StateFlow<Boolean> = _isLiveConnected.asStateFlow()

    fun markConnected() {
        serviceConnected.set(true)
        lastHeartbeatMillis.set(System.currentTimeMillis())
        _isLiveConnected.value = true
    }

    fun recordEventHeartbeat(nowMillis: Long = System.currentTimeMillis()) {
        serviceConnected.set(true)
        lastHeartbeatMillis.set(nowMillis)
        if (!_isLiveConnected.value) _isLiveConnected.value = true
    }

    fun markDisconnected() {
        serviceConnected.set(false)
        _isLiveConnected.value = false
    }

    fun isConnected(): Boolean = serviceConnected.get()
    fun lastHeartbeat(): Long = lastHeartbeatMillis.get()
}
