package com.cairocoder.mikrotekmanager.model

import com.cairocoder.mikrotekmanager.util.AppLanguage

enum class RouterProtocol(val labelAr: String, val labelEn: String, val defaultPort: Int, val defaultTlsPort: Int) {
    REST_V7("REST API (RouterOS v7)", "REST API (RouterOS v7)", 80, 443),
    NATIVE_API("Native API (v6 / v7)", "Native API (v6 / v7)", 8728, 8729);

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

enum class ConnectionMode(val labelAr: String, val labelEn: String) {
    AUTO("تلقائي (Wi-Fi ثم VPN)", "Auto (Wi-Fi then VPN)"),
    LOCAL("محلي (Wi-Fi)", "Local (Wi-Fi)"),
    WIREGUARD("عن بُعد (VPN)", "Remote (VPN)");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

enum class ActiveRoute(val badgeAr: String, val badgeEn: String) {
    DEMO("تجريبي", "Demo"),
    LOCAL("متصل بالبيت (Wi-Fi)", "Home Wi-Fi"),
    WIREGUARD("متصل عن بُعد (VPN)", "Remote (VPN)"),
    DISCONNECTED("غير متصل", "Disconnected");

    fun badge(lang: AppLanguage): String = if (lang == AppLanguage.EN) badgeEn else badgeAr
}

enum class RouterApiBadgeStatus(val labelAr: String, val labelEn: String) {
    READY("الراوتر متصل", "Router Ready"),
    SYNCING("جاري المزامنة…", "Syncing…"),
    RETRYING("إعادة المحاولة…", "Retrying…"),
    OFFLINE("الراوتر غير متصل", "Router Offline"),
    DEMO("تجريبي", "Demo");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

enum class RefreshInterval(val seconds: Int, val labelAr: String, val labelEn: String) {
    SEC_5(5, "5 ثواني", "5s"),
    SEC_10(10, "10 ثواني", "10s"),
    SEC_30(30, "30 ثانية", "30s"),
    MANUAL(0, "يدوي", "Manual");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

enum class DeviceStatus {
    PENDING,
    APPROVED,
    BLOCKED
}

enum class DeviceSortOption(val labelAr: String, val labelEn: String) {
    TOTAL_USAGE("الأعلى استهلاكًا", "Top Usage"),
    LIVE_SPEED("السرعة الحالية", "Live Speed"),
    NAME("الاسم", "Name");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

enum class DeviceType(val labelAr: String, val labelEn: String) {
    PHONE("موبايل", "Phone"),
    TABLET("تابلت", "Tablet"),
    LAPTOP("لابتوب", "Laptop"),
    TV("تلفزيون", "TV"),
    GAMING("ألعاب", "Gaming"),
    IOT("جهاز ذكي", "IoT"),
    OTHER("أخرى", "Other");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr

    companion object {
        fun guessFromName(hostName: String, nickname: String = ""): DeviceType {
            val s = (hostName + " " + nickname).lowercase()
            return when {
                s.contains("ipad") || s.contains("galaxy tab") || s.contains("tab s") ||
                    s.contains("tab a") || s.contains("matepad") || s.contains("mediapad") ||
                    s.contains("xiaomi pad") || s.contains("redmi pad") || s.contains("tablet") ||
                    s.contains("تابلت") -> TABLET
                s.contains("iphone") || s.contains("galaxy") || s.contains("honor") ||
                    s.contains("redmi") || s.contains("pixel") || s.contains("xiaomi") ||
                    s.contains("huawei") || s.contains("oppo") || s.contains("vivo") ||
                    s.contains("phone") || s.contains("موبايل") -> PHONE
                s.contains("macbook") || s.contains("laptop") || s.contains("desktop") ||
                    s.contains("thinkpad") || s.contains("surface") || s.contains("mbp") ||
                    s.contains("لابتوب") || s.contains("pc") -> LAPTOP
                s.contains("tv") || s.contains("qled") || s.contains("oled") ||
                    s.contains("bravia") || s.contains("webos") || s.contains("appletv") ||
                    s.contains("chromecast") || s.contains("تلفزيون") -> TV
                s.contains("ps5") || s.contains("ps4") || s.contains("playstation") ||
                    s.contains("xbox") || s.contains("nintendo") || s.contains("switch") ||
                    s.contains("بلايستيشن") -> GAMING
                s.contains("esp") || s.contains("tuya") || s.contains("shelly") ||
                    s.contains("cam") || s.contains("camera") || s.contains("printer") ||
                    s.contains("echo") || s.contains("alexa") || s.contains("nest") ||
                    s.contains("tp-link") || s.contains("wa1201") -> IOT
                else -> OTHER
            }
        }
    }
}

enum class DataQuotaPreset(val bytes: Long, val labelAr: String, val labelEn: String) {
    MB_100(100L * 1024L * 1024L, "100 ميجا", "100 MB"),
    MB_500(500L * 1024L * 1024L, "500 ميجا", "500 MB"),
    GB_1(1L * 1024L * 1024L * 1024L, "1 جيجا", "1 GB"),
    GB_2(2L * 1024L * 1024L * 1024L, "2 جيجا", "2 GB"),
    GB_3(3L * 1024L * 1024L * 1024L, "3 جيجا", "3 GB"),
    GB_10(10L * 1024L * 1024L * 1024L, "10 جيجا", "10 GB"),
    UNLIMITED(0L, "غير محدود", "Unlimited");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

data class BedtimeSchedule(
    val startTime: String = "22:00",
    val endTime: String = "07:00",
    val enabled: Boolean = true
)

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
    val activeRoute: ActiveRoute = ActiveRoute.DISCONNECTED,
    val temperatureC: Int? = null,
    val voltage: String = ""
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
    val disabled: Boolean = false,
    val classId: String = "",
    val clientId: String = "",
    val server: String = ""
)

data class AddressListEntry(
    val id: String,
    val list: String,
    val address: String,
    val comment: String = "",
    val disabled: Boolean = false,
    val timeout: String = "",
    val creationTime: String = ""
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

data class NeighborEntry(
    val macAddress: String,
    val address: String = "",
    val identity: String = "",
    val platform: String = "",
    val board: String = ""
)

data class FirewallRule(
    val id: String,
    val chain: String,
    val action: String,
    val comment: String = "",
    val disabled: Boolean = false,
    val srcMacAddress: String = "",
    val time: String = "",
    val srcAddress: String = "",
    val protocol: String = "",
    val dstPort: String = "",
    val tlsHost: String = "",
    val connectionState: String = "",
    val srcAddressList: String = "",
    val dstAddressList: String = "",
    val dynamic: Boolean = false
)

data class NatRule(
    val id: String,
    val chain: String,
    val action: String,
    val srcAddress: String = "",
    val protocol: String = "",
    val dstPort: String = "",
    val toAddresses: String = "",
    val toPorts: String = "",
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
    val maxLimit: String,
    val quotaBytes: Long = 0L,
    val isPaused: Boolean = false,
    val pauseTimeout: String = "",
    val bedtimeSchedule: BedtimeSchedule? = null,
    val deviceType: DeviceType = DeviceType.OTHER,
    val vendorName: String = "",
    val osHint: String = "",
    val isRandomizedMac: Boolean = false,
    val resolvedName: String = "",
    val requestedAtMillis: Long? = null,
    val approvedAtMillis: Long? = null,
    val blockedAtMillis: Long? = null,
    val blockedApps: Set<String> = emptySet(),
    val recommendedNameAr: String? = null,
    val recommendedNameEn: String? = null,
    val recommendationReason: String? = null,
    val neighborHint: String = "",
    val categoryId: String? = null,
    val safeDnsEnabled: Boolean = false,
    val customBlockedDomains: Set<String> = emptySet(),
    val exactModel: String = "",
    val discoverySource: String = "",
    val dhcpClassId: String = "",
    val dhcpClientId: String = "",
    val dhcpServer: String = ""
) {
    fun recommendedName(isArabic: Boolean): String? =
        if (isArabic) recommendedNameAr ?: recommendedNameEn else recommendedNameEn ?: recommendedNameAr
    val displayName: String
        get() = nickname.ifBlank { exactModel.ifBlank { resolvedName.ifBlank { hostName.ifBlank { "جهاز غير مسمى ($ip)" } } } }

    val totalBytes: Long
        get() = downloadBytes + uploadBytes

    val totalRateBps: Long
        get() = downloadRateBps + uploadRateBps

    val hasSpeedLimit: Boolean
        get() = maxLimit.isNotBlank() && maxLimit != "0/0" && maxLimit != "unlimited"

    val hasDataQuota: Boolean
        get() = quotaBytes > 0L

    val quotaProgress: Float
        get() = if (quotaBytes <= 0L) 0f else (totalBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0f, 1f)

    val isQuotaExceeded: Boolean
        get() = quotaBytes > 0L && totalBytes >= quotaBytes
}

data class RouterSnapshot(
    val devices: List<NetworkDevice>,
    val defaultBlockRuleId: String?,
    val defaultBlockEnabled: Boolean,
    val activeRoute: ActiveRoute,
    val connectedHost: String,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
    val homeWideSafeDnsEnabled: Boolean = false
)
