package com.cairocoder.mikrotekmanager.vpn

enum class VpnSetupMode(val labelAr: String) {
    AUTO_SETUP("إعداد تلقائي"),
    MANUAL("إدخال يدوي"),
    IMPORT_OVPN("استيراد .ovpn")
}

enum class VpnConnectionState(val labelAr: String) {
    DISCONNECTED("VPN غير متصل"),
    CONNECTING("جاري الاتصال..."),
    CONNECTED("VPN متصل"),
    ERROR("خطأ في VPN")
}

data class VpnProfileSummary(
    val remoteHost: String,
    val remotePort: Int,
    val protocol: String,
    val hasInlineCa: Boolean,
    val hasInlineCert: Boolean,
    val hasInlineKey: Boolean,
    val requiresUserPass: Boolean,
    val routes: List<String> = emptyList()
)

data class VpnConfig(
    val setupMode: VpnSetupMode = VpnSetupMode.AUTO_SETUP,
    val profileContent: String = "",
    val profileName: String = "",
    val serverHost: String = "",
    val serverPort: Int = 443,
    val protocol: String = "tcp",
    val username: String = "",
    val password: String = "",
    val caCertPem: String = "",
    val autoConnectOnRemote: Boolean = true,
    val wanIpHint: String = "",
    val configuredAtMillis: Long = 0L
) {
    val isConfigured: Boolean
        get() = effectiveProfileContent().isNotBlank() && serverHost.isNotBlank()

    fun effectiveProfileContent(lanHost: String = "192.168.88.1"): String {
        if (profileContent.isNotBlank()) return profileContent
        if (serverHost.isBlank()) return ""
        return OvpnProfileBuilder.buildClientProfile(
            host = serverHost,
            port = serverPort,
            protocol = protocol,
            lanSubnet = OvpnProfileBuilder.deriveLanNetwork(lanHost),
            vpnSubnet = "10.10.20.0",
            caPem = caCertPem.ifBlank { null }
        )
    }
}

data class VpnAutoSetupResult(
    val ddnsHost: String,
    val wanIpHint: String,
    val vpnUsername: String,
    val caName: String,
    val serverCertName: String,
    val config: VpnConfig
)
