package com.opalfocus.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WebBlockerTest {

    @Test
    fun `matches custom domain case-insensitively and ignores path`() {
        val blocked = WebBlocker.matchBlockedUrl(
            urlText = "https://www.YouTube.com/watch?v=123",
            blockAdultWebsites = false,
            customBlockedDomains = setOf("youtube.com", "reddit.com")
        )
        assertEquals("youtube.com", blocked)
    }

    @Test
    fun `does not false-positive on unrelated domains or partial substring`() {
        val result = WebBlocker.matchBlockedUrl(
            urlText = "developer.android.com/reference",
            blockAdultWebsites = true,
            customBlockedDomains = setOf("youtube.com")
        )
        assertNull(result)
    }

    @Test
    fun `blocks adult domain only when blockAdultWebsites is enabled`() {
        val disabled = WebBlocker.matchBlockedUrl(
            urlText = "pornhub.com/video",
            blockAdultWebsites = false,
            customBlockedDomains = emptySet()
        )
        val enabled = WebBlocker.matchBlockedUrl(
            urlText = "pornhub.com/video",
            blockAdultWebsites = true,
            customBlockedDomains = emptySet()
        )
        assertNull(disabled)
        assertEquals("pornhub", enabled)
    }

    @Test
    fun `respects domain boundaries and ignores malformed or oversized urls`() {
        // Must NOT false-positive on "mybox.company" when "x.com" is blocked
        val benignSimilar = WebBlocker.matchBlockedUrl(
            urlText = "https://mybox.company/workspace",
            blockAdultWebsites = true,
            customBlockedDomains = setOf("x.com", "  ", "a", "reddit.com/r/all")
        )
        assertNull(benignSimilar)

        val exactSubdomain = WebBlocker.matchBlockedUrl(
            urlText = "https://mobile.x.com/explore",
            blockAdultWebsites = false,
            customBlockedDomains = setOf("x.com")
        )
        assertEquals("x.com", exactSubdomain)

        val oversized = "https://example.com/" + "a".repeat(2500)
        assertNull(
            WebBlocker.matchBlockedUrl(
                urlText = oversized,
                blockAdultWebsites = true,
                customBlockedDomains = setOf("example.com")
            )
        )
    }

    @Test
    fun `matches google search queries and Arabic haram queries when filtering is active`() {
        val googleQuery = "https://www.google.com/search?q=facebook.com"
        assertEquals(
            "facebook.com",
            WebBlocker.matchBlockedUrl(googleQuery, blockAdultWebsites = false, customBlockedDomains = setOf("www.facebook.com"))
        )

        val arabicQuery = "افلام سكس"
        assertNotNull(
            WebBlocker.matchBlockedUrl(arabicQuery, blockAdultWebsites = true, customBlockedDomains = emptySet())
        )
    }

    @Test
    fun `blocks manual domains like google_com across schemes subdomains and findBlockedMatch candidates`() {
        val clean = WebBlocker.sanitizeDomain("https://www.Google.com:443/search?q=test")
        assertEquals("google.com", clean)

        // Simulates Chrome returning non-matching placeholder hint first alongside real URL node text
        val match = WebBlocker.findBlockedMatch(
            candidates = listOf("Search or type web address", "accounts.google.com/v3/signin"),
            blockExplicitSites = false,
            customBlockedDomains = setOf("google.com")
        )
        assertEquals("google.com", match)
    }
}
