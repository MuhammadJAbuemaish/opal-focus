package com.opalfocus.app.service

import org.junit.Assert.assertEquals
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
        assertEquals("Adult Website", enabled)
    }
}
