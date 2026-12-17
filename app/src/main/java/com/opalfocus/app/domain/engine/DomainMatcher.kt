package com.opalfocus.app.domain.engine

import java.net.IDN
import java.util.Locale

/**
 * Pure Kotlin, zero-dependency, public-suffix-aware Domain & URL Normalization Engine.
 * Matching runs 100% on-device with zero logging or persistence of visited URLs.
 */
object DomainMatcher {

    private val MULTI_PART_TLDS = setOf(
        "co.uk", "org.uk", "gov.uk", "ac.uk", "me.uk",
        "com.eg", "edu.eg", "gov.eg", "org.eg",
        "com.sa", "edu.sa", "gov.sa",
        "com.ae", "co.jp", "ne.jp", "or.jp",
        "com.au", "net.au", "org.au",
        "com.br", "com.mx", "co.in", "com.tr", "com.cn"
    )

    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
    private val URL_CANDIDATE_REGEX = Regex(
        "(?:[a-zA-Z][a-zA-Z0-9+.-]*://)?(?:[^\\s/@]+@)?([\\p{L}0-9-]+(?:\\.[\\p{L}0-9-]+)+)(?::\\d+)?(?:/[^\\s]*)?"
    )

    val EXPLICIT_DOMAIN_MARKERS = setOf(
        "pornhub", "xvideos", "xnxx", "xhamster", "redtube", "youporn",
        "onlyfans", "fansly", "chaturbate", "bongacams", "stripchat",
        "cam4", "livejasmin", "myfreecams", "spankbang", "txxx",
        "hqporner", "eporner", "youjizz", "tnaflix", "xtube",
        "tube8", "beeg", "brazzers", "bangbros", "naughtyamerica",
        "realitykings", "rule34", "nhentai", "hanime", "hentai",
        "javhd", "motherless", "efukt", "erome", "simpcity",
        "fapello", "coomer", "desisex", "indiansex", "arabsex", "sexarab",
        "porn", "xxx", "nsfw",
        "سكس", "افلام سكس", "مواقع سكس", "نيك", "بورن", "اباحية", "اباحيه"
    )

    /**
     * Normalizes a user rule domain or browser URL into a canonical lowercase punycode host:
     * - Strips scheme, user:pass@ userinfo, :port, /path, ?query, #fragment, and trailing dots.
     * - Converts IDN Unicode hosts (e.g. bücher.de) to ASCII punycode (xn--bcher-kva.de).
     * - Strips leading "www.", "m.", and "mobile." prefixes when followed by a full domain.
     */
    fun normalizeHost(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.length > 2048 || trimmed.any { it.isWhitespace() || it < ' ' }) return null
        var value = trimmed.lowercase(Locale.US)

        value = value.replace(SCHEME_REGEX, "")
        value = value.substringBefore('/').substringBefore('?').substringBefore('#')
        if ('@' in value) {
            value = value.substringAfterLast('@')
        }
        // Strip port (avoid corrupting IPv6 literals if present)
        if (':' in value && !value.startsWith("[")) {
            value = value.substringBefore(':')
        }
        value = value.trimEnd('.').trimStart('.')
        if (value.isBlank() || '.' !in value) return null

        val ascii = runCatching { IDN.toASCII(value, IDN.ALLOW_UNASSIGNED) }
            .getOrNull()
            ?.lowercase(Locale.US)
            ?.trimEnd('.') ?: return null

        var stripped = ascii
        while (true) {
            val next = when {
                stripped.startsWith("www.") && stripped.count { it == '.' } >= 2 -> stripped.removePrefix("www.")
                stripped.startsWith("m.") && stripped.count { it == '.' } >= 2 -> stripped.removePrefix("m.")
                stripped.startsWith("mobile.") && stripped.count { it == '.' } >= 2 -> stripped.removePrefix("mobile.")
                else -> stripped
            }
            if (next == stripped) break
            stripped = next
        }

        if (stripped.length !in 3..253 || '.' !in stripped || stripped.contains("..")) return null
        val labels = stripped.split('.')
        if (labels.any { it.isEmpty() || it.length > 63 || !isValidHostLabel(it) }) return null
        return stripped
    }

    /**
     * Public-suffix-aware registrable domain (eTLD+1), e.g.:
     * "docs.google.com" -> "google.com", "news.bbc.co.uk" -> "bbc.co.uk".
     */
    fun registrableDomain(normalizedHost: String): String {
        val parts = normalizedHost.split('.')
        if (parts.size <= 2) return normalizedHost
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (lastTwo in MULTI_PART_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    /**
     * Extracts all normalized hostnames present in an omnibox text / URL string.
     */
    fun extractHosts(input: String?): List<String> {
        if (input.isNullOrBlank() || input.length > 2048) return emptyList()
        val results = LinkedHashSet<String>()
        URL_CANDIDATE_REGEX.findAll(input).forEach { match ->
            val rawHost = match.groupValues.getOrNull(1).orEmpty()
            normalizeHost(rawHost)?.let { results.add(it) }
        }
        // Scan query & fragment values (e.g. ?q=facebook.com, &url=instagram.com) without matching path filenames
        val queryStart = input.indexOf('?')
        val fragStart = input.indexOf('#')
        val extraParts = buildList {
            if (queryStart >= 0) add(input.substring(queryStart + 1))
            if (fragStart >= 0) add(input.substring(fragStart + 1))
        }
        for (extra in extraParts) {
            extra.split('&', '=', '#', '?', ',', ';', ' ', '\n', '\t').forEach { part ->
                val clean = part.trim()
                if ('.' in clean && !clean.startsWith("/")) {
                    normalizeHost(clean)?.let { results.add(it) }
                }
            }
        }
        return results.toList()
    }

    /**
     * Exact host or strict subdomain boundary match:
     * - "instagram.com" matches "instagram.com" and "reels.instagram.com"
     * - "evil-instagram.com" does NOT match "instagram.com"
     */
    fun matchesDomain(candidateNormalizedHost: String, ruleNormalizedDomain: String): Boolean {
        if (candidateNormalizedHost == ruleNormalizedDomain) return true
        return candidateNormalizedHost.endsWith(".$ruleNormalizedDomain")
    }

    /**
     * Matches raw UI text / URL against a set of blocked domains and/or bundled explicit markers.
     * Supports browsers that display only a bare domain/word in truncated bars as well as full URLs.
     */
    fun findBlockedMatch(
        candidates: List<String>,
        blockExplicitSites: Boolean,
        customBlockedDomains: Set<String>
    ): String? {
        if (!blockExplicitSites && customBlockedDomains.isEmpty()) return null
        val normalizedRules = customBlockedDomains.mapNotNull(::normalizeHost).toHashSet()

        for (rawCandidate in candidates) {
            if (rawCandidate.isBlank() || rawCandidate.length > 2048) continue
            val lower = rawCandidate.lowercase(Locale.US).trim()

            if (blockExplicitSites) {
                val explicitHit = EXPLICIT_DOMAIN_MARKERS.firstOrNull { marker ->
                    hasTokenBoundary(lower, marker)
                }
                if (explicitHit != null) return explicitHit
            }

            if (normalizedRules.isNotEmpty()) {
                val hosts = extractHosts(rawCandidate)
                for (host in hosts) {
                    // O(1) exact + walk parent subdomains cleanly
                    var check: String? = host
                    while (check != null) {
                        if (check in normalizedRules) return check
                        val dotIdx = check.indexOf('.')
                        check = if (dotIdx >= 0 && dotIdx + 1 < check.length) {
                            check.substring(dotIdx + 1).takeIf { '.' in it }
                        } else null
                    }
                }
                // Handle truncated/host-only omnibox text without trailing TLD dot edge cases
                normalizeHost(rawCandidate)?.let { single ->
                    var check: String? = single
                    while (check != null) {
                        if (check in normalizedRules) return check
                        val dotIdx = check.indexOf('.')
                        check = if (dotIdx >= 0 && dotIdx + 1 < check.length) {
                            check.substring(dotIdx + 1).takeIf { '.' in it }
                        } else null
                    }
                }
            }
        }
        return null
    }

    private fun isValidHostLabel(label: String): Boolean {
        if (label.startsWith('-') || label.endsWith('-')) return false
        return label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
    }

    private fun hasTokenBoundary(text: String, token: String): Boolean {
        var idx = 0
        while (idx <= text.length - token.length) {
            val found = text.indexOf(token, idx)
            if (found < 0) return false
            val beforeOk = found == 0 || !(text[found - 1].isLetterOrDigit() || text[found - 1] == '-')
            val afterPos = found + token.length
            val afterOk = afterPos == text.length || !(text[afterPos].isLetterOrDigit() || text[afterPos] == '-')
            if (beforeOk && afterOk) return true
            idx = found + 1
        }
        return false
    }
}
