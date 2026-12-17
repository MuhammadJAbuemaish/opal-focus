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
                    // Ignore placeholder prompts when URL bar is idle/empty
                    if (txt.isNotBlank() && "." in txt && !txt.contains("search or type", ignoreCase = true)) {
                        signals.add(txt)
                    } else if (desc.isNotBlank() && ("http://" in desc.lowercase() || "https://" in desc.lowercase())) {
                        signals.add(desc)
                    }
                    safeRecycle(node, rootNode, eventSource)
                }
            }
        }

        // Strategy (a): Known omnibox/address-bar view IDs ONLY (never arbitrary webpage body text)
        collectDirectIds(rootNode)

        if (signals.isEmpty() && windows.isNotEmpty()) {
            for (win in windows.take(4)) {
                val winRoot = runCatching { win.root }.getOrNull() ?: continue
                val pkg = winRoot.packageName?.toString().orEmpty()
                if (pkg == browserPkg || BrowserRegistry.isKnownBrowser(context, pkg)) {
                    collectDirectIds(winRoot)
                }
                safeRecycle(winRoot, rootNode, eventSource)
            }
        }

        // Strategy (b): Restricted fallback inspecting ONLY editable URL/omnibox controls (never page links/discover cards)
        if (signals.isEmpty() && rootNode != null) {
            scanShallowFallback(rootNode, maxNodes = 80, outSignals = signals, onFlags = { customTab, incog ->
                if (customTab) isCustomTab = true
                if (incog) isIncognito = true
            }, rootNode = rootNode, eventSource = eventSource)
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
            val desc = node.contentDescription?.toString()?.trim().orEmpty()

            if ("custom_tab" in viewId || "cct_" in viewId) onFlags(true, false)
            if ("incognito" in viewId || "incognito" in desc.lowercase()) onFlags(false, true)

            val isOmniboxViewId = "url_bar" in viewId ||
                "url_field" in viewId ||
                "omnibox" in viewId ||
                "address_bar" in viewId ||
                "location_bar" in viewId
            val isEditableAddress = node.isEditable && ("url" in viewId || "address" in viewId || "search" in viewId || "omnibox" in viewId)

            if (isOmniboxViewId || isEditableAddress) {
                val txt = node.text?.toString()?.trim().orEmpty()
                if (txt.isNotBlank() && "." in txt && !txt.contains("search or type", ignoreCase = true)) {
                    outSignals.add(txt)
                }
            }

            if (outSignals.size >= 4) {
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
