package com.cairocoder.mikrotekmanager.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TrafficFlowStatus(
    val enabled: Boolean = false,
    val targetHost: String = DEFAULT_COLLECTOR_HOST,
    val targetPort: Int = DEFAULT_COLLECTOR_PORT,
    val version: String = "9",
    val targetExists: Boolean = false,
    val fastTrackActive: Boolean = false
) {
    val isFullyActive: Boolean get() = enabled && targetExists

    companion object {
        const val DEFAULT_COLLECTOR_HOST = "91.229.245.170"
        const val DEFAULT_COLLECTOR_PORT = 2055
        const val DEFAULT_CLOUD_API_URL = "https://mikroguard.cairocoder.com"
    }
}

data class DnsCacheEntry(
    val domain: String,
    val ip: String
)

data class CollectorStatus(
    val ok: Boolean = false,
    val running: Boolean = false,
    val port: Int = TrafficFlowStatus.DEFAULT_COLLECTOR_PORT,
    val packetsReceived: Long = 0L,
    val flowsProcessed: Long = 0L,
    val lastPacketAt: Long = 0L,
    val lastRouterIp: String = "",
    val totalSessions: Long = 0L,
    val dnsEntries: Long = 0L
)

data class DeepDeviceSummary(
    val deviceIp: String,
    val deviceMac: String,
    val deviceName: String,
    val bytesDown: Long,
    val bytesUp: Long,
    val totalBytes: Long,
    val durationSec: Long,
    val sessionCount: Int,
    val topCategory: String,
    val topApp: String
)

data class HourlyTrafficPoint(
    val hourEpoch: Long,
    val bytesDown: Long,
    val bytesUp: Long,
    val durationSec: Long
) {
    val totalBytes: Long get() = bytesDown + bytesUp
}

data class DeviceCategoryUsage(
    val category: String,
    val bytesDown: Long,
    val bytesUp: Long,
    val totalBytes: Long,
    val durationSec: Long,
    val appCount: Int,
    val sessionCount: Int
)

data class DeviceCategoryBreakdown(
    val device: String,
    val fromEpoch: Long,
    val toEpoch: Long,
    val totalBytesDown: Long,
    val totalBytesUp: Long,
    val totalBytes: Long,
    val totalDurationSec: Long,
    val totalSessions: Int,
    val hourly: List<HourlyTrafficPoint>,
    val categories: List<DeviceCategoryUsage>
)

data class DeviceAppUsage(
    val appName: String,
    val category: String,
    val bytesDown: Long,
    val bytesUp: Long,
    val totalBytes: Long,
    val durationSec: Long,
    val sessionCount: Int,
    val topDomains: List<String>,
    val lastActiveAt: Long
)

data class AppUsageSession(
    val id: Long,
    val appName: String,
    val category: String,
    val domain: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationSec: Long,
    val bytesDown: Long,
    val bytesUp: Long,
    val totalBytes: Long
)

enum class DrillDownLevel {
    CATEGORIES,
    APPS,
    SESSIONS
}

data class DeepDrillDownState(
    val isOpen: Boolean = false,
    val deviceIp: String = "",
    val deviceMac: String = "",
    val deviceName: String = "",
    val exactModel: String = "",
    val fromEpoch: Long = 0L,
    val toEpoch: Long = 0L,
    val level: DrillDownLevel = DrillDownLevel.CATEGORIES,
    val selectedCategory: String? = null,
    val selectedApp: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val categoryBreakdown: DeviceCategoryBreakdown? = null,
    val apps: List<DeviceAppUsage> = emptyList(),
    val sessions: List<AppUsageSession> = emptyList()
) {
    val deviceQueryKey: String
        get() = deviceMac.ifBlank { deviceIp }

    fun stepBack(): DeepDrillDownState = when (level) {
        DrillDownLevel.SESSIONS -> copy(
            level = DrillDownLevel.APPS,
            selectedApp = null,
            sessions = emptyList(),
            error = null,
            isLoading = false
        )
        DrillDownLevel.APPS -> copy(
            level = DrillDownLevel.CATEGORIES,
            selectedCategory = null,
            apps = emptyList(),
            error = null,
            isLoading = false
        )
        DrillDownLevel.CATEGORIES -> DeepDrillDownState()
    }
}

object DeepAnalyticsFormatter {
    fun categoryLabel(category: String, isAr: Boolean): String = when (category.lowercase()) {
        "streaming" -> if (isAr) "البث والفيديو" else "Streaming & Video"
        "social" -> if (isAr) "سوشيال ميديا" else "Social Media"
        "messaging" -> if (isAr) "رسائل ومكالمات" else "Messaging & Calls"
        "gaming" -> if (isAr) "ألعاب" else "Gaming"
        "browsing" -> if (isAr) "تصفح ومواقع" else "Web & Browsing"
        "cloud_updates" -> if (isAr) "النظام والتحديثات" else "System & Updates"
        else -> if (isAr) "أخرى" else "Other"
    }

    fun formatDuration(seconds: Long, isAr: Boolean): String {
        val s = seconds.coerceAtLeast(0L)
        if (s < 60L) {
            return if (isAr) "$s ثانية" else "${s}s"
        }
        val hours = s / 3600L
        val mins = (s % 3600L) / 60L
        return when {
            hours > 0L && mins > 0L -> if (isAr) "$hours ساعة $mins دقيقة" else "${hours}h ${mins}m"
            hours > 0L -> if (isAr) "$hours ساعة" else "${hours}h"
            else -> if (isAr) "$mins دقيقة" else "${mins}m"
        }
    }

    fun formatSessionTimeRange(
        startedAtSec: Long,
        endedAtSec: Long,
        isAr: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val locale = if (isAr) Locale("ar") else Locale.US
        val fmt = DateTimeFormatter.ofPattern("hh:mm a", locale).withZone(zoneId)
        val startStr = fmt.format(Instant.ofEpochSecond(startedAtSec))
        val endStr = fmt.format(Instant.ofEpochSecond(endedAtSec))
        return if (startStr == endStr) startStr else "$startStr – $endStr"
    }

    fun formatSessionDate(
        epochSec: Long,
        isAr: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val locale = if (isAr) Locale("ar") else Locale.US
        val fmt = DateTimeFormatter.ofPattern("dd MMM", locale).withZone(zoneId)
        return fmt.format(Instant.ofEpochSecond(epochSec))
    }

    fun formatHourLabel(
        hourEpochSec: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val fmt = DateTimeFormatter.ofPattern("HH", Locale.US).withZone(zoneId)
        return fmt.format(Instant.ofEpochSecond(hourEpochSec))
    }
}

/** Hardware identifiers read from the connected MikroTik (any field may be blank). */
data class RouterHardwareIdentity(
    val serialNumber: String = "",
    val macAddress: String = "",
    val identity: String = "",
    val publicAddress: String = ""
)

/** Response of POST /api/v1/analytics/register. */
data class CloudRouterRegistration(
    val ok: Boolean,
    val routerId: String,
    val token: String,
    val routerWanIp: String = "",
    val collectorHost: String = TrafficFlowStatus.DEFAULT_COLLECTOR_HOST,
    val collectorPort: Int = TrafficFlowStatus.DEFAULT_COLLECTOR_PORT
)
