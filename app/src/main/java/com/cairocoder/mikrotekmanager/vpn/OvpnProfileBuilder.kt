package com.cairocoder.mikrotekmanager.vpn

import java.security.SecureRandom

object OvpnProfileBuilder {

    private val passwordAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
    private val secureRandom = SecureRandom()

    fun generateStrongPassword(length: Int = 24): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(passwordAlphabet[secureRandom.nextInt(passwordAlphabet.length)])
        }
        return sb.toString()
    }

    fun deriveLanNetwork(localHost: String): String {
        val parts = localHost.trim().split(".")
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            return "${parts[0]}.${parts[1]}.${parts[2]}.0"
        }
        return "192.168.88.0"
    }

    fun buildClientProfile(
        host: String,
        port: Int = 443,
        protocol: String = "tcp",
        lanSubnet: String = "192.168.88.0",
        vpnSubnet: String = "10.10.20.0",
        caPem: String? = null
    ): String {
        val cleanHost = host.trim()
        val safePort = if (port in 1..65535) port else 443
        val protoDirective = if (protocol.trim().lowercase().startsWith("udp")) "udp" else "tcp-client"
        val cleanCa = caPem?.trim().orEmpty()

        val sb = StringBuilder()
        sb.appendLine("client")
        sb.appendLine("dev tun")
        sb.appendLine("proto $protoDirective")
        sb.appendLine("remote $cleanHost $safePort")
        sb.appendLine("resolv-retry infinite")
        sb.appendLine("nobind")
        sb.appendLine("persist-key")
        sb.appendLine("persist-tun")
        if (cleanCa.isNotBlank()) {
            sb.appendLine("remote-cert-tls server")
        }
        sb.appendLine("cipher AES-256-GCM")
        sb.appendLine("data-ciphers AES-256-GCM:AES-256-CBC")
        sb.appendLine("data-ciphers-fallback AES-256-CBC")
        sb.appendLine("auth SHA256")
        sb.appendLine("auth-user-pass")
        sb.appendLine("route-nopull")
        sb.appendLine("route $lanSubnet 255.255.255.0")
        sb.appendLine("route $vpnSubnet 255.255.255.0")
        sb.appendLine("verb 3")
        if (cleanCa.isNotBlank()) {
            sb.appendLine("<ca>")
            sb.appendLine(cleanCa)
            sb.appendLine("</ca>")
        }
        return sb.toString()
    }

    fun parseProfile(content: String): VpnProfileSummary {
        var remoteHost = ""
        var remotePort = 443
        var protocol = "tcp"
        var requiresUserPass = false
        val routes = mutableListOf<String>()

        var inInlineBlock = false
        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            if (line.startsWith("<") && !line.startsWith("</")) {
                inInlineBlock = true
                continue
            }
            if (line.startsWith("</")) {
                inInlineBlock = false
                continue
            }
            if (inInlineBlock) continue

            val tokens = line.split(Regex("\\s+"))
            when (tokens.firstOrNull()?.lowercase()) {
                "remote" -> {
                    if (tokens.size >= 2 && remoteHost.isBlank()) {
                        remoteHost = tokens[1]
                        if (tokens.size >= 3) {
                            remotePort = tokens[2].toIntOrNull() ?: remotePort
                        }
                        if (tokens.size >= 4) {
                            protocol = normalizeProto(tokens[3])
                        }
                    }
                }
                "proto" -> {
                    if (tokens.size >= 2) {
                        protocol = normalizeProto(tokens[1])
                    }
                }
                "port" -> {
                    if (tokens.size >= 2) {
                        remotePort = tokens[1].toIntOrNull() ?: remotePort
                    }
                }
                "auth-user-pass" -> requiresUserPass = true
                "route" -> {
                    if (tokens.size >= 3) {
                        routes += "${tokens[1]} / ${tokens[2]}"
                    } else if (tokens.size == 2) {
                        routes += tokens[1]
                    }
                }
            }
        }

        val hasCa = content.contains("<ca>", ignoreCase = true) && content.contains("</ca>", ignoreCase = true)
        val hasCert = content.contains("<cert>", ignoreCase = true) && content.contains("</cert>", ignoreCase = true)
        val hasKey = content.contains("<key>", ignoreCase = true) && content.contains("</key>", ignoreCase = true)

        return VpnProfileSummary(
            remoteHost = remoteHost,
            remotePort = remotePort,
            protocol = protocol,
            hasInlineCa = hasCa,
            hasInlineCert = hasCert,
            hasInlineKey = hasKey,
            requiresUserPass = requiresUserPass,
            routes = routes
        )
    }

    fun validateProfile(content: String): String? {
        if (content.isBlank()) return "ملف إعدادات OpenVPN فارغ"
        val summary = parseProfile(content)
        if (summary.remoteHost.isBlank()) {
            return "ملف OpenVPN لا يحتوي على عنوان السيرفر (remote)"
        }
        if (summary.remotePort !in 1..65535) {
            return "رقم البورت في ملف OpenVPN غير صالح"
        }
        return null
    }

    private fun normalizeProto(raw: String): String {
        return if (raw.trim().lowercase().startsWith("udp")) "udp" else "tcp"
    }
}
