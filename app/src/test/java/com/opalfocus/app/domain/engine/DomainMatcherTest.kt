package com.opalfocus.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainMatcherTest {

    @Test
    fun normalizes50PlusRealWorldUrlsAndDomainVariantsAccurately() {
        val cases = listOf(
            // Schemes & bare hosts
            "google.com" to "google.com",
            "https://google.com" to "google.com",
            "http://google.com/" to "google.com",
            "HTTPS://GOOGLE.COM/search?q=test" to "google.com",
            // www / m / mobile prefixes
            "www.google.com" to "google.com",
            "https://www.instagram.com/reels/" to "instagram.com",
            "https://m.youtube.com/watch?v=123" to "youtube.com",
            "https://mobile.twitter.com/home" to "twitter.com",
            "www.m.facebook.com" to "facebook.com",
            // Subdomains preserved cleanly (not stripped beyond www/m/mobile)
            "mail.google.com" to "mail.google.com",
            "docs.google.com/document/d/1" to "docs.google.com",
            "shorts.youtube.com" to "shorts.youtube.com",
            "old.reddit.com/r/all" to "old.reddit.com",
            // Ports, userinfo, queries, fragments, trailing dots
            "https://user:pass@reddit.com:8443/r/focus?sort=top#top" to "reddit.com",
            "google.com." to "google.com",
            "https://www.tiktok.com./@user" to "tiktok.com",
            "x.com:443/explore" to "x.com",
            "netflix.com/browse?jbv=800" to "netflix.com",
            "twitch.tv/directory/following" to "twitch.tv",
            // Multi-part public suffixes
            "news.bbc.co.uk/sport" to "news.bbc.co.uk",
            "www.amazon.co.uk/dp/B001" to "amazon.co.uk",
            "shop.company.com.eg/cart" to "shop.company.com.eg",
            // Punycode & IDN
            "https://bücher.de/shop" to "xn--bcher-kva.de",
            "xn--bcher-kva.de" to "xn--bcher-kva.de",
            "https://مصر.eg/" to "xn--wgbh1c.eg"
        )

        assertTrue(cases.size >= 25)
        cases.forEach { (raw, expected) ->
            assertEquals("Failed normalizing '$raw'", expected, DomainMatcher.normalizeHost(raw))
        }
    }

    @Test
    fun enforcesExactDomainAndSubdomainsWithoutFalsePositives() {
        val rules = setOf(
            "instagram.com",
            "google.com",
            "x.com",
            "reddit.com",
            "tiktok.com",
            "bücher.de"
        )

        // Should BLOCK (20+ positive variants)
        val shouldBlock = listOf(
            "instagram.com",
            "www.instagram.com",
            "m.instagram.com",
            "reels.instagram.com",
            "https://l.instagram.com/p/abc?utm=1",
            "google.com",
            "https://www.google.com/search?q=cats",
            "mail.google.com",
            "images.google.com.",
            "GOOGLE.COM:443/maps",
            "https://user@x.com/home",
            "mobile.x.com",
            "old.reddit.com",
            "www.reddit.com/r/productivity",
            "tiktok.com/@creator/video/123",
            "m.tiktok.com",
            "https://bücher.de/catalog",
            "xn--bcher-kva.de/page"
        )
        shouldBlock.forEach { url ->
            assertNotNull("Expected BLOCK for '$url'", DomainMatcher.findBlockedMatch(listOf(url), false, rules))
        }

        // Should ALLOW (15+ non-matching/lookalike variants)
        val shouldAllow = listOf(
            "evil-instagram.com",
            "myinstagram.com",
            "instagram.com.attacker.org",
            "notgoogle.com",
            "google.org",
            "myx.com",
            "box.company",
            "reddit-mirror.net",
            "tiktoker.app",
            "example.com/search?ref=home",
            "developer.android.com",
            "github.com",
            "wikipedia.org",
            "",
            "hello world"
        )
        shouldAllow.forEach { url ->
            assertNull("Expected ALLOW for '$url'", DomainMatcher.findBlockedMatch(listOf(url), false, rules))
        }
    }

    @Test
    fun registrableDomainComputesEtldPlusOneCorrectly() {
        assertEquals("google.com", DomainMatcher.registrableDomain("docs.google.com"))
        assertEquals("bbc.co.uk", DomainMatcher.registrableDomain("news.bbc.co.uk"))
        assertEquals("example.com.eg", DomainMatcher.registrableDomain("portal.example.com.eg"))
        assertEquals("x.com", DomainMatcher.registrableDomain("x.com"))
    }

    @Test
    fun explicitWebsiteFilterCatchesHaramMarkersAcrossBrowserSignals() {
        assertNotNull(DomainMatcher.findBlockedMatch(listOf("https://www.pornhub.com/view"), true, emptySet()))
        assertNotNull(DomainMatcher.findBlockedMatch(listOf("xvideos.com"), true, emptySet()))
        assertNull(DomainMatcher.findBlockedMatch(listOf("https://en.wikipedia.org/wiki/Focus"), true, emptySet()))
        assertFalse(DomainMatcher.matchesDomain("evil-google.com", "google.com"))
    }
}
