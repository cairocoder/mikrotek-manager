package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.RouterHardwareIdentity
import java.security.MessageDigest

/**
 * v2.0.2: derives a stable, non-reversible router id for zero-config cloud registration.
 * Prefers the RouterBoard serial number; falls back to a stable MAC; then identity + host.
 * The result is a lowercase SHA-256 hex string (64 chars), safe to send to the server.
 */
object CloudRouterIdentity {
    fun deriveRouterId(hw: RouterHardwareIdentity?, fallbackHost: String, localHost: String = ""): String {
        val serial = hw?.serialNumber?.trim()?.uppercase().orEmpty()
        val mac = hw?.macAddress?.trim()?.uppercase()?.replace('-', ':').orEmpty()
        val identity = hw?.identity?.trim().orEmpty()
        val seed = when {
            serial.isNotBlank() -> "serial:" + serial
            mac.isNotBlank() && mac != "00:00:00:00:00:00" -> "mac:" + mac
            else -> "host:" + identity.lowercase() + "|" + localHost.trim().lowercase().ifBlank { fallbackHost.trim().lowercase() }
        }
        return sha256Hex("mikroguard-router-v1|" + seed)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Returns the value only when it is a public (routable) IPv4 address, else "". */
    fun publicIpv4OrEmpty(value: String?): String {
        val v = value?.trim().orEmpty()
        val parts = v.split('.')
        if (parts.size != 4) return ""
        val o = parts.map { it.toIntOrNull() ?: return "" }
        if (o.any { it !in 0..255 }) return ""
        val a = o[0]
        val b = o[1]
        val privateOrReserved = a == 0 || a == 10 || a == 127 || a >= 224 ||
            (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
            (a == 169 && b == 254) || (a == 100 && b in 64..127)
        return if (privateOrReserved) "" else v
    }
}

/**
 * Pure decision logic for automatic registration (unit-tested).
 */
object CloudAutoRegistrationPolicy {
    /** Register when we have no token yet, or when the cloud rejected our token with 401. */
    fun shouldRegister(currentToken: String?, lastError: Throwable?): Boolean =
        currentToken.isNullOrBlank() ||
            com.cairocoder.mikrotekmanager.network.DeepAnalyticsClient.isUnauthorized(lastError)
}
