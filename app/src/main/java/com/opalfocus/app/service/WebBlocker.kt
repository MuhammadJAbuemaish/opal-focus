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
     */
    fun matchBlockedUrl(
        urlText: String?,
        blockAdultWebsites: Boolean,
        customBlockedDomains: Set<String>
    ): String? {
        if (urlText.isNullOrBlank()) return null
        val lower = urlText.lowercase().trim()
        // Ignore search queries without domain/url structure unless exact domain match
        if (blockAdultWebsites) {
            val hit = ADULT_DOMAIN_MARKERS.firstOrNull { it in lower }
            if (hit != null) return hit
        }
        for (domain in customBlockedDomains) {
            val clean = domain.lowercase().trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
            if (clean.length >= 3 && clean in lower) {
                return clean
            }
        }
        return null
    }
}
