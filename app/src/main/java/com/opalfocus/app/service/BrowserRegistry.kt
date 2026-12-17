package com.opalfocus.app.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import org.json.JSONObject

data class BrowserSpec(
    val packageName: String,
    val displayName: String,
    val urlBarIds: List<String>
)

/**
 * Data-driven browser URL-bar registry loaded once from assets/browser_registry.json
 * with built-in safe defaults and Android 11+ <queries> installed-browser discovery.
 */
object BrowserRegistry {

    @Volatile
    private var loadedSpecs: Map<String, BrowserSpec>? = null

    fun ensureLoaded(context: Context): Map<String, BrowserSpec> {
        loadedSpecs?.let { return it }
        val parsed = runCatching {
            val jsonStr = context.assets.open("browser_registry.json").bufferedReader().use { it.readText() }
            parseRegistryJson(jsonStr)
        }.getOrElse { FALLBACK_SPECS }
        loadedSpecs = parsed.ifEmpty { FALLBACK_SPECS }
        return loadedSpecs!!
    }

    fun isKnownBrowser(context: Context, packageName: String): Boolean =
        ensureLoaded(context).containsKey(packageName)

    fun isKnownBrowser(packageName: String): Boolean =
        (loadedSpecs ?: FALLBACK_SPECS).containsKey(packageName)

    fun candidateUrlBarIds(context: Context, packageName: String): List<String> =
        ensureLoaded(context)[packageName]?.urlBarIds
            ?: FALLBACK_SPECS[packageName]?.urlBarIds
            ?: emptyList()

    /**
     * Finds installed browser packages capable of handling HTTPS links (via <queries> in Manifest).
     */
    fun getInstalledBrowserPackages(context: Context): Set<String> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        return runCatching {
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .mapNotNull { it.activityInfo?.packageName }
                .filter { it.isNotBlank() && it != context.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    internal fun parseRegistryJson(rawJson: String): Map<String, BrowserSpec> {
        val root = JSONObject(rawJson)
        val arr = root.getJSONArray("browsers")
        val map = LinkedHashMap<String, BrowserSpec>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val pkg = obj.optString("package").trim()
            if (pkg.isBlank()) continue
            val name = obj.optString("name", pkg)
            val idsArr = obj.optJSONArray("urlBarIds")
            val ids = buildList {
                if (idsArr != null) {
                    for (j in 0 until idsArr.length()) {
                        idsArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            map[pkg] = BrowserSpec(pkg, name, ids)
        }
        return map
    }

    private val FALLBACK_SPECS: Map<String, BrowserSpec> = listOf(
        BrowserSpec("com.android.chrome", "Google Chrome", listOf("com.android.chrome:id/url_bar", "com.android.chrome:id/search_box_text")),
        BrowserSpec("com.chrome.beta", "Chrome Beta", listOf("com.chrome.beta:id/url_bar")),
        BrowserSpec("com.chrome.dev", "Chrome Dev", listOf("com.chrome.dev:id/url_bar")),
        BrowserSpec("com.microsoft.emmx", "Edge", listOf("com.microsoft.emmx:id/url_bar")),
        BrowserSpec("com.brave.browser", "Brave", listOf("com.brave.browser:id/url_bar")),
        BrowserSpec("org.mozilla.firefox", "Firefox", listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view")),
        BrowserSpec("org.mozilla.fenix", "Firefox Nightly", listOf("org.mozilla.fenix:id/mozac_browser_toolbar_url_view")),
        BrowserSpec("org.mozilla.focus", "Firefox Focus", listOf("org.mozilla.focus:id/display_url")),
        BrowserSpec("com.sec.android.app.sbrowser", "Samsung Internet", listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text")),
        BrowserSpec("com.opera.browser", "Opera", listOf("com.opera.browser:id/url_field")),
        BrowserSpec("com.opera.mini.native", "Opera Mini", listOf("com.opera.mini.native:id/url_field")),
        BrowserSpec("com.opera.gx", "Opera GX", listOf("com.opera.gx:id/url_field")),
        BrowserSpec("com.duckduckgo.mobile.android", "DuckDuckGo", listOf("com.duckduckgo.mobile.android:id/omnibarTextInput")),
        BrowserSpec("com.vivaldi.browser", "Vivaldi", listOf("com.vivaldi.browser:id/url_bar")),
        BrowserSpec("com.kiwibrowser.browser", "Kiwi Browser", listOf("com.kiwibrowser.browser:id/url_bar")),
        BrowserSpec("com.mi.globalbrowser", "Mi Browser", listOf("com.mi.globalbrowser:id/url_field", "com.mi.globalbrowser:id/search_box_text")),
        BrowserSpec("com.xiaomi.browser", "Xiaomi Browser", listOf("com.xiaomi.browser:id/url")),
        BrowserSpec("com.google.android.googlequicksearchbox", "Google App", listOf("com.google.android.googlequicksearchbox:id/omnibox_text"))
    ).associateBy { it.packageName }
}
