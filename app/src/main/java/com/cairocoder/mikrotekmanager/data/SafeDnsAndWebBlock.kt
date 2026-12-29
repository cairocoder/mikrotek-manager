package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import java.util.Locale

object SafeDnsAndWebBlock {

    const val CLOUDFLARE_FAMILY_DNS = "1.1.1.3"
    const val SAFEDNS_PREFIX = "mikroguard:safedns:"
    const val WEBBLOCK_PREFIX = "mikroguard:webblock:"

    // v1.9.3: router-wide (network-wide) Home-Wide +18 Safe DNS — exactly 3 rules, independent of device count.
    const val HOMEWIDE_UDP_COMMENT = "mikroguard:safedns:homewide:udp"
    const val HOMEWIDE_TCP_COMMENT = "mikroguard:safedns:homewide:tcp"
    const val HOMEWIDE_DOT_COMMENT = "mikroguard:safedns:homewide:dot"
    const val HOMEWIDE_NAT_DST_NOT = "!1.1.1.3"
    const val FALLBACK_LAN_SUBNET = "192.168.0.0/16"

    fun isHomeWideSafeDnsComment(comment: String): Boolean {
        val c = comment.trim()
        return c.equals(HOMEWIDE_UDP_COMMENT, ignoreCase = true) ||
            c.equals(HOMEWIDE_TCP_COMMENT, ignoreCase = true) ||
            c.equals(HOMEWIDE_DOT_COMMENT, ignoreCase = true)
    }

    /** Any MikroGuard Safe DNS rule that belongs to a single device (v1.9.0 - v1.9.2 per-device rules). */
    fun isPerDeviceSafeDnsComment(comment: String): Boolean {
        val c = comment.trim()
        return c.startsWith(SAFEDNS_PREFIX, ignoreCase = true) && !isHomeWideSafeDnsComment(c)
    }

    /** Home-wide protection is ON when any enabled mikroguard:safedns:homewide:* rule exists. */
    fun parseHomeWideSafeDnsEnabled(
        natRules: List<NatRule>,
        firewallRules: List<FirewallRule> = emptyList()
    ): Boolean =
        natRules.any { !it.disabled && isHomeWideSafeDnsComment(it.comment) } ||
            firewallRules.any { !it.disabled && isHomeWideSafeDnsComment(it.comment) }

    private fun parseIpv4(raw: String?): List<Int>? {
        val s = raw?.trim()?.substringBefore('/')?.substringBefore(':')?.trim().orEmpty()
        val parts = s.split('.')
        if (parts.size != 4) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        if (nums.any { it !in 0..255 }) return null
        return nums
    }

    fun isPrivateIpv4(raw: String?): Boolean {
        val p = parseIpv4(raw) ?: return false
        return p[0] == 10 || (p[0] == 172 && p[1] in 16..31) || (p[0] == 192 && p[1] == 168)
    }

    private fun slash24(raw: String): String {
        val p = parseIpv4(raw)!!
        return p[0].toString() + "." + p[1] + "." + p[2] + ".0/24"
    }

    /**
     * Derives the LAN /24 that the router-wide rules apply to:
     * 1) the router's LAN IP from settings (localHost) when it is a private IPv4,
     * 2) otherwise the most common /24 among the given device IPs (approved devices),
     * 3) otherwise 192.168.0.0/16.
     */
    fun deriveLanSubnet(lanHost: String?, deviceIps: List<String> = emptyList()): String {
        if (isPrivateIpv4(lanHost)) return slash24(lanHost!!)
        val counts = LinkedHashMap<String, Int>()
        for (ip in deviceIps) {
            if (!isPrivateIpv4(ip)) continue
            val key = slash24(ip)
            counts[key] = (counts[key] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: FALLBACK_LAN_SUBNET
    }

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
