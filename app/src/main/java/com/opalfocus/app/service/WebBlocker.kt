package com.opalfocus.app.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Lightweight browser URL-bar inspector for Opal's "Never allowed" adult website & custom domain blocking.
 * Only runs when the foreground app is a known browser AND domain/adult filtering is enabled.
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
        "org.mozilla.firefox",
        "com.mi.globalbrowser",
        "com.duckduckgo.mobile.android"
    )

    private val URL_VIEW_IDS = listOf(
        "url_bar",
        "location_bar_edit_text",
        "url_field",
        "mozac_browser_toolbar_url_view",
        "search_box_text",
        "omnibox_text"
    )

    private val ADULT_DOMAIN_MARKERS = listOf(
        "pornhub",
        "xvideos",
        "xnxx",
        "xhamster",
        "redtube",
        "youporn",
        "onlyfans.com",
        "chaturbate",
        "bongacams",
        "spankbang",
        "rule34",
        "nhentai",
        "eporner"
    )

    fun extractUrlBarText(rootNode: AccessibilityNodeInfo?): String? {
        if (rootNode == null) return null
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(rootNode)
        var visited = 0
        while (stack.isNotEmpty() && visited < 70) {
            val node = stack.removeLast()
            visited++
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (URL_VIEW_IDS.any { it in viewId }) {
                val text = node.text?.toString()?.trim()
                if (!text.isNullOrBlank()) return text
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(stack::addLast)
            }
        }
        return null
    }

    /**
     * Pure evaluator suitable for unit testing.
     * Validates host/domain boundaries so e.g. blocking "x.com" never false-positives on "mybox.company".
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
            val hit = ADULT_DOMAIN_MARKERS.firstOrNull { marker ->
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
        (c in 'a'..'z') || (c in '0'..'9') || c == '-'
}
