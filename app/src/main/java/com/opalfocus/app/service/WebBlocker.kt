package com.opalfocus.app.service

import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * High-speed, BFS-based browser & search inspector for Opal's "Never allowed" website protection.
 * Uses Breadth-First Search across the active window, interactive windows, and event source so
 * Chrome/MIUI omnibox URLs and search queries are inspected immediately before deep page DOM nodes.
 */
object WebBlocker {

    val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.brave.browser",
        "com.sec.android.app.sbrowser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.mi.globalbrowser",
        "com.xiaomi.browser",
        "com.android.browser",
        "com.duckduckgo.mobile.android",
        "com.kiwibrowser.browser",
        "com.vivaldi.browser",
        "com.UCMobile.intl",
        "com.uc.browser.en",
        "com.google.android.googlequicksearchbox",
        "com.miui.browser",
        "com.heytap.browser",
        "com.oplus.browser",
        "com.yandex.browser",
        "com.opera.touch",
        "com.ecosia.android",
        "org.mozilla.focus",
        "mark.via.gp",
        "org.chromium.webview_shell"
    )

    private val DIRECT_URL_NODE_IDS = listOf(
        "com.android.chrome:id/url_bar",
        "com.android.chrome:id/search_box_text",
        "com.chrome.beta:id/url_bar",
        "com.chrome.dev:id/url_bar",
        "com.brave.browser:id/url_bar",
        "com.microsoft.emmx:id/url_bar",
        "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        "com.mi.globalbrowser:id/url_field",
        "com.mi.globalbrowser:id/search_box_text",
        "com.xiaomi.browser:id/url",
        "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
        "org.mozilla.fenix:id/mozac_browser_toolbar_url_view",
        "com.google.android.googlequicksearchbox:id/search_plate",
        "com.google.android.googlequicksearchbox:id/googleapp_search_box",
        "com.google.android.googlequicksearchbox:id/omnibox_text",
        "com.android.chrome:id/location_bar_status",
        "com.opera.browser:id/url_field",
        "com.duckduckgo.mobile.android:id/omnibarTextInput"
    )

    private val URL_VIEW_IDS = listOf(
        "url_bar",
        "location_bar_edit_text",
        "url_field",
        "url_edit",
        "url_input",
        "address_bar",
        "title_bar",
        "mozac_browser_toolbar_url_view",
        "search_box_text",
        "search_src_text",
        "search_plate",
        "omnibox_text",
        "line_1"
    )

    private val EXPLICIT_MARKERS = listOf(
        "pornhub",
        "xvideos",
        "xnxx",
        "xhamster",
        "redtube",
        "youporn",
        "onlyfans",
        "fansly",
        "chaturbate",
        "bongacams",
        "stripchat",
        "cam4",
        "livejasmin",
        "myfreecams",
        "spankbang",
        "txxx",
        "hqporner",
        "eporner",
        "youjizz",
        "tnaflix",
        "xtube",
        "tube8",
        "beeg",
        "brazzers",
        "bangbros",
        "naughtyamerica",
        "realitykings",
        "rule34",
        "nhentai",
        "hanime",
        "hentai",
        "javhd",
        "motherless",
        "efukt",
        "erome",
        "simpcity",
        "fapello",
        "coomer",
        "desisex",
        "indiansex",
        "arabsex",
        "sexarab",
        "porn",
        "xxx",
        "nsfw",
        "سكس",
        "افلام سكس",
        "مواقع سكس",
        "نيك",
        "بورن",
        "اباحية",
        "اباحيه"
    )

    /**
     * Collects candidate URL / search strings cleanly:
     * 1. Ultra-fast <1ms direct lookup via `findAccessibilityNodeInfosByViewId` on Chrome/MIUI/Firefox/Google omniboxes.
     * 2. BFS fallback across event source, active window, and interactive windows so top toolbars are visited first.
     */
    fun extractBrowserSignals(
        eventSource: AccessibilityNodeInfo?,
        rootNode: AccessibilityNodeInfo?,
        windows: List<AccessibilityWindowInfo> = emptyList()
    ): List<String> {
        val signals = LinkedHashSet<String>()

        fun scanDirectIds(root: AccessibilityNodeInfo?) {
            if (root == null) return
            for (resId in DIRECT_URL_NODE_IDS) {
                val found = runCatching { root.findAccessibilityNodeInfosByViewId(resId) }.getOrNull() ?: continue
                for (n in found) {
                    val txt = n.text?.toString()?.trim()
                    if (!txt.isNullOrBlank()) signals.add(txt)
                    val desc = n.contentDescription?.toString()?.trim()
                    if (!desc.isNullOrBlank() && ("." in desc || "http" in desc.lowercase())) {
                        signals.add(desc)
                    }
                }
            }
        }

        fun scanTreeBfs(start: AccessibilityNodeInfo?, maxNodes: Int) {
            if (start == null) return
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

                val isUrlNode = URL_VIEW_IDS.any { it in viewId } ||
                    "url" in viewId ||
                    "omnibox" in viewId ||
                    "address" in viewId ||
                    "edittext" in cls ||
                    "webview" in cls
                if (isUrlNode || "." in txt || "http" in txt.lowercase()) {
                    if (txt.isNotBlank()) signals.add(txt)
                }
                if (("webview" in cls || isUrlNode || "." in desc || "http" in desc.lowercase()) && desc.isNotBlank()) {
                    signals.add(desc)
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let(queue::addLast)
                }
            }
        }

        // Always gather direct omnibox IDs AND BFS across active root, event source, and interactive windows
        // so non-matching search hints never mask real URLs/WebViews elsewhere in the window tree.
        scanDirectIds(rootNode)
        scanDirectIds(eventSource)
        scanTreeBfs(eventSource, 70)
        scanTreeBfs(rootNode, 240)
        if (windows.isNotEmpty()) {
            for (win in windows.take(5)) {
                val winRoot = win.root ?: continue
                val pkg = winRoot.packageName?.toString().orEmpty()
                if (pkg in BROWSER_PACKAGES) {
                    scanDirectIds(winRoot)
                    scanTreeBfs(winRoot, 140)
                }
            }
        }
        return signals.toList()
    }

    fun extractUrlBarText(rootNode: AccessibilityNodeInfo?): String? =
        extractBrowserSignals(null, rootNode).firstOrNull()

    fun findBlockedMatch(
        candidates: List<String>,
        blockExplicitSites: Boolean,
        customBlockedDomains: Set<String>
    ): String? {
        for (text in candidates) {
            val hit = matchBlockedUrl(text, blockExplicitSites, customBlockedDomains)
            if (hit != null) return hit
        }
        return null
    }

    /**
     * Pure evaluator suitable for unit testing.
     * Validates host/word boundaries so e.g. blocking "x.com" never false-positives on "mybox.company".
     */
    fun matchBlockedUrl(
        urlText: String?,
        blockAdultWebsites: Boolean,
        customBlockedDomains: Set<String>
    ): String? {
        if (urlText.isNullOrBlank()) return null
        val lower = urlText.lowercase().trim()
        if (lower.length > 2048) return null

        if (blockAdultWebsites) {
            val hit = EXPLICIT_MARKERS.firstOrNull { marker ->
                containsHostOrWordBoundary(lower, marker)
            }
            if (hit != null) return hit
        }
        for (domain in customBlockedDomains) {
            val clean = sanitizeDomain(domain)
            if (clean != null && containsHostOrWordBoundary(lower, clean)) {
                return clean
            }
        }
        return null
    }

    fun sanitizeDomain(raw: String): String? {
        val clean = raw.lowercase().trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore(":")
            .trimStart('.')
            .trim()
        if (clean.length < 3 || clean.length > 253 || clean.any { it.isWhitespace() }) return null
        return clean
    }

    private fun containsHostOrWordBoundary(text: String, token: String): Boolean {
        var startIndex = 0
        while (startIndex <= text.length - token.length) {
            val idx = text.indexOf(token, startIndex)
            if (idx < 0) return false
            val beforeOk = idx == 0 || !isDomainChar(text[idx - 1])
            val afterPos = idx + token.length
            val afterOk = afterPos == text.length || !isDomainChar(text[afterPos])
            if (beforeOk && afterOk) return true
            startIndex = idx + 1
        }
        return false
    }

    private fun isDomainChar(c: Char): Boolean =
        c.isLetterOrDigit() || c == '-'
}

