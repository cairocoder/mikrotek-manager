package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import java.util.Locale

object SafeDnsAndWebBlock {

    const val CLOUDFLARE_FAMILY_DNS = "1.1.1.3"
    const val SAFEDNS_PREFIX = "mikroguard:safedns:"
    const val WEBBLOCK_PREFIX = "mikroguard:webblock:"

    private val DOMAIN_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")

    fun safeDnsUdpComment(mac: String): String = "${SAFEDNS_PREFIX}udp:${mac.trim().uppercase(Locale.US)}"

    fun safeDnsTcpComment(mac: String): String = "${SAFEDNS_PREFIX}tcp:${mac.trim().uppercase(Locale.US)}"

    fun safeDnsDotComment(mac: String): String = "${SAFEDNS_PREFIX}dot:${mac.trim().uppercase(Locale.US)}"

    fun isSafeDnsCommentForMac(comment: String, mac: String): Boolean {
        val cleanMac = mac.trim().uppercase(Locale.US)
        if (cleanMac.isEmpty()) return false
        val c = comment.trim()
        return c.equals(safeDnsUdpComment(cleanMac), ignoreCase = true) ||
            c.equals(safeDnsTcpComment(cleanMac), ignoreCase = true) ||
            c.equals(safeDnsDotComment(cleanMac), ignoreCase = true)
    }

    fun parseSafeDnsEnabledForMac(
        mac: String,
        natRules: List<NatRule>,
        firewallRules: List<FirewallRule> = emptyList()
    ): Boolean {
        val cleanMac = mac.trim().uppercase(Locale.US)
        if (cleanMac.isEmpty()) return false
        val hasNat = natRules.any { r ->
            !r.disabled && isSafeDnsCommentForMac(r.comment, cleanMac)
        }
        if (hasNat) return true
        return firewallRules.any { r ->
            !r.disabled && r.comment.trim().equals(safeDnsDotComment(cleanMac), ignoreCase = true)
        }
    }

    fun normalizeDomain(raw: String): String? {
        var s = raw.trim().lowercase(Locale.US)
        if (s.isEmpty()) return null
        s = s.removePrefix("https://").removePrefix("http://")
        s = s.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        s = s.trim().trimStart('.').trimEnd('.')
        if (s.startsWith("www.")) {
            s = s.removePrefix("www.")
        }
        if (s.length > 253 || !DOMAIN_REGEX.matches(s)) return null
        val tld = s.substringAfterLast('.')
        if (tld.length < 2 || tld.all { it.isDigit() }) return null
        return s
    }

    fun webBlockPrefixForMac(mac: String): String =
        "$WEBBLOCK_PREFIX${mac.trim().uppercase(Locale.US)}:"

    fun webBlockComment(mac: String, normalizedDomain: String): String =
        "${webBlockPrefixForMac(mac)}${normalizedDomain.trim().lowercase(Locale.US)}"

    fun tlsHostForDomain(normalizedDomain: String): String =
        "*${normalizedDomain.trim().lowercase(Locale.US)}"

    fun parseCustomBlockedDomainsForMac(mac: String, firewallRules: List<FirewallRule>): Set<String> {
        val cleanMac = mac.trim().uppercase(Locale.US)
        if (cleanMac.isEmpty()) return emptySet()
        val prefix = webBlockPrefixForMac(cleanMac)
        val result = LinkedHashSet<String>()
        for (r in firewallRules) {
            if (r.disabled) continue
            val c = r.comment.trim()
            if (c.startsWith(prefix, ignoreCase = true)) {
                val dom = c.substring(prefix.length).trim().lowercase(Locale.US)
                if (dom.isNotEmpty()) result.add(dom)
            }
        }
        return result
    }
}
