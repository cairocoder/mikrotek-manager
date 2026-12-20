package com.cairocoder.mikrotekmanager.model

enum class RouterProtocol(val labelAr: String, val defaultPort: Int, val defaultTlsPort: Int) {
    REST_V7("REST API (RouterOS v7)", 80, 443),
    NATIVE_API("Native API (v6 / v7)", 8728, 8729)
}

enum class ConnectionMode(val labelAr: String) {
    AUTO("تلقائي (Wi-Fi ثم VPN)"),
    LOCAL("محلي (Wi-Fi)"),
    WIREGUARD("عن بُعد (VPN)")
}

enum class ActiveRoute(val badgeAr: String) {
    DEMO("تجريبي"),
    LOCAL("متصل بالبيت (Wi-Fi)"),
    WIREGUARD("متصل عن بُعد (VPN)"),
    DISCONNECTED("غير متصل")
}

enum class RefreshInterval(val seconds: Int, val labelAr: String) {
    SEC_5(5, "5 ثواني"),
    SEC_10(10, "10 ثواني"),
    SEC_30(30, "30 ثانية"),
    MANUAL(0, "يدوي")
}

enum class DeviceStatus {
    PENDING,
    APPROVED,
    BLOCKED
}

enum class DeviceSortOption(val labelAr: String) {
    TOTAL_USAGE("الأعلى استهلاكًا"),
    LIVE_SPEED("السرعة الحالية"),
    NAME("الاسم")
}

data class RouterSettings(
    val localHost: String = "192.168.88.1",
    val wireguardHost: String = "10.10.20.1",
    val port: Int = 80,
    val username: String = "mikrotek_app",
    val password: String = "",
    val protocol: RouterProtocol = RouterProtocol.REST_V7,
    val useTls: Boolean = false,
    val connectionMode: ConnectionMode = ConnectionMode.AUTO,
    val refreshInterval: RefreshInterval = RefreshInterval.SEC_10,
    val demoMode: Boolean = false
)

data class RouterInfo(
    val identity: String = "MikroTik",
    val boardName: String = "",
    val version: String = "",
    val cpuLoad: Int = 0,
    val uptime: String = "",
    val freeMemoryBytes: Long = 0L,
    val totalMemoryBytes: Long = 0L,
    val connectedHost: String = "",
    val activeRoute: ActiveRoute = ActiveRoute.DISCONNECTED
)

data class DhcpLease(
    val id: String,
    val address: String,
    val macAddress: String,
    val hostName: String = "",
    val comment: String = "",
    val status: String = "",
    val dynamic: Boolean = true,
    val lastSeen: String = "",
    val disabled: Boolean = false
)

data class AddressListEntry(
    val id: String,
    val list: String,
    val address: String,
    val comment: String = "",
    val disabled: Boolean = false
)

data class SimpleQueueEntry(
    val id: String,
    val name: String,
    val target: String,
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val uploadRateBps: Long = 0L,
    val downloadRateBps: Long = 0L,
    val maxLimit: String = "0/0",
    val comment: String = "",
    val disabled: Boolean = false
)

data class FirewallRule(
    val id: String,
    val chain: String,
    val action: String,
    val comment: String = "",
    val disabled: Boolean = false
)

data class NetworkDevice(
    val ip: String,
    val macAddress: String,
    val hostName: String,
    val nickname: String,
    val status: DeviceStatus,
    val isOnline: Boolean,
    val lastSeen: String,
    val isStaticLease: Boolean,
    val leaseId: String?,
    val approvedListId: String?,
    val rejectedListId: String?,
    val queueId: String?,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val downloadRateBps: Long,
    val uploadRateBps: Long,
    val maxLimit: String
) {
    val displayName: String
        get() = nickname.ifBlank { hostName.ifBlank { "جهاز غير مسمى ($ip)" } }

    val totalBytes: Long
        get() = downloadBytes + uploadBytes

    val totalRateBps: Long
        get() = downloadRateBps + uploadRateBps

    val hasSpeedLimit: Boolean
        get() = maxLimit.isNotBlank() && maxLimit != "0/0" && maxLimit != "unlimited"
}

data class RouterSnapshot(
    val devices: List<NetworkDevice>,
    val defaultBlockRuleId: String?,
    val defaultBlockEnabled: Boolean,
    val activeRoute: ActiveRoute,
    val connectedHost: String,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)
