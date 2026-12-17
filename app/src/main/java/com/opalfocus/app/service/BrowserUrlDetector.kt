package com.opalfocus.app.service

import android.content.Context
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.opalfocus.app.BuildConfig

/**
 * Battery-safe Accessibility URL-bar detector:
 * Strategy (a): Direct O(1) lookup via findAccessibilityNodeInfosByViewId(id) from BrowserRegistry.
 * Strategy (b): Shallow bounded BFS fallback inspecting editable / omnibox URL nodes.
 * Never logs or persists visited URLs in release builds; safely recycles obtained child nodes on API < 34.
 */
object BrowserUrlDetector {

    private const val TAG = "FocusBrowserDebug"

    data class DetectionResult(
        val candidates: List<String>,
        val isCustomTab: Boolean,
        val isLikelyIncognito: Boolean
    )

    fun extractCandidates(
        context: Context,
        browserPkg: String,
        eventSource: AccessibilityNodeInfo?,
        rootNode: AccessibilityNodeInfo?,
        windows: List<AccessibilityWindowInfo> = emptyList(),
        eventTexts: List<String> = emptyList(),
        className: String? = null
    ): DetectionResult {
        val signals = LinkedHashSet<String>()
        eventTexts.forEach { if (it.isNotBlank()) signals.add(it.trim()) }

        var isCustomTab = className?.contains("CustomTab", ignoreCase = true) == true
        var isIncognito = false

        val candidateIds = BrowserRegistry.candidateUrlBarIds(context, browserPkg)

        fun collectDirectIds(targetRoot: AccessibilityNodeInfo?) {
            if (targetRoot == null) return
            for (viewId in candidateIds) {
                val nodes = runCatching { targetRoot.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull() ?: continue
                for (node in nodes) {
                    val txt = node.text?.toString()?.trim().orEmpty()
                    val desc = node.contentDescription?.toString()?.trim().orEmpty()
                    if (txt.isNotBlank()) signals.add(txt)
                    if (desc.isNotBlank() && ("." in desc || "http" in desc.lowercase())) {
                        signals.add(desc)
                    }
                    safeRecycle(node, rootNode, eventSource)
                }
            }
        }

        // Strategy (a): Known view IDs across active root + interactive browser windows
        collectDirectIds(rootNode)
        if (signals.isEmpty() && eventSource != null) {
            eventSource.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(signals::add)
        }

        // Collect fallback candidates only if Strategy (a) returned empty, avoiding heavy tree walks
        if (signals.isEmpty() && rootNode != null) {
            scanShallowFallback(rootNode, maxNodes = 90, outSignals = signals, onFlags = { customTab, incog ->
                if (customTab) isCustomTab = true
                if (incog) isIncognito = true
            }, rootNode = rootNode, eventSource = eventSource)
        }

        if (signals.isEmpty() && windows.isNotEmpty()) {
            for (win in windows.take(4)) {
                val winRoot = runCatching { win.root }.getOrNull() ?: continue
                val pkg = winRoot.packageName?.toString().orEmpty()
                if (pkg == browserPkg || BrowserRegistry.isKnownBrowser(context, pkg)) {
                    collectDirectIds(winRoot)
                    if (signals.isEmpty()) {
                        scanShallowFallback(winRoot, maxNodes = 65, outSignals = signals, onFlags = { customTab, incog ->
                            if (customTab) isCustomTab = true
                            if (incog) isIncognito = true
                        }, rootNode = rootNode, eventSource = eventSource)
                    }
                }
                safeRecycle(winRoot, rootNode, eventSource)
            }
        }

        return DetectionResult(
            candidates = signals.toList(),
            isCustomTab = isCustomTab,
            isLikelyIncognito = isIncognito
        )
    }

    private fun scanShallowFallback(
        start: AccessibilityNodeInfo,
        maxNodes: Int,
        outSignals: MutableSet<String>,
        onFlags: (customTab: Boolean, incognito: Boolean) -> Unit,
        rootNode: AccessibilityNodeInfo?,
        eventSource: AccessibilityNodeInfo?
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(start)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val cls = node.className?.toString()?.lowercase().orEmpty()
            val txt = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()

            if ("custom_tab" in viewId || "cct_" in viewId) onFlags(true, false)
            if ("incognito" in viewId || "incognito" in desc.lowercase()) onFlags(false, true)

            val looksLikeUrlField = node.isEditable ||
                "url" in viewId ||
                "omnibox" in viewId ||
                "address" in viewId ||
                "location_bar" in viewId ||
                "edittext" in cls

            if (looksLikeUrlField || "." in txt || "http" in txt.lowercase()) {
                if (txt.isNotBlank()) outSignals.add(txt)
            }
            if ((looksLikeUrlField || "." in desc || "http" in desc.lowercase()) && desc.isNotBlank()) {
                outSignals.add(desc)
            }

            if (outSignals.size >= 8) {
                while (queue.isNotEmpty()) {
                    safeRecycle(queue.removeFirst(), rootNode, eventSource)
                }
                safeRecycle(node, rootNode, eventSource)
                return
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(queue::addLast)
            }
            if (node !== start) {
                safeRecycle(node, rootNode, eventSource)
            }
        }
        while (queue.isNotEmpty()) {
            safeRecycle(queue.removeFirst(), rootNode, eventSource)
        }
    }

    /**
     * Debug-only node-tree dump to discover exact viewIdResourceName per browser/device.
     * Compiled as a no-op in release builds so visited URLs are never logged.
     */
    fun debugDumpWindowIfDebug(eventType: Int, pkg: String, root: AccessibilityNodeInfo?) {
        if (!BuildConfig.DEBUG || root == null) return
        val sb = StringBuilder()
        sb.append("eventType=").append(eventType).append(" pkg=").append(pkg).append('\n')
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        var count = 0
        while (queue.isNotEmpty() && count < 45) {
            val (n, depth) = queue.removeFirst()
            count++
            val vid = n.viewIdResourceName ?: "-"
            val cls = n.className ?: "-"
            val txt = n.text?.toString()?.take(60) ?: ""
            sb.append("  ".repeat(depth.coerceAtMost(6)))
                .append(cls).append(" id=").append(vid)
                .append(" txt=").append(txt).append('\n')
            for (i in 0 until n.childCount) {
                n.getChild(i)?.let { queue.addLast(it to (depth + 1)) }
            }
            if (n !== root) safeRecycle(n, root, null)
        }
        Log.d(TAG, sb.toString())
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(
        node: AccessibilityNodeInfo,
        root: AccessibilityNodeInfo?,
        source: AccessibilityNodeInfo?
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            node !== root &&
            node !== source
        ) {
            runCatching { node.recycle() }
        }
    }
}
