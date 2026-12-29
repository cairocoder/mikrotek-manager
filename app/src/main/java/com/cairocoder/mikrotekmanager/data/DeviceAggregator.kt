package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterSnapshot
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.util.DeviceIdentifier
import com.cairocoder.mikrotekmanager.util.Formatters
import com.cairocoder.mikrotekmanager.util.OuiOnlineLookup
import com.cairocoder.mikrotekmanager.util.QuotaAndScheduleHelper
import com.cairocoder.mikrotekmanager.util.TimestampFormatter

object DeviceAggregator {

    const val LIST_APPROVED = "approved_devices"
    const val LIST_REJECTED = "rejected_devices"
    const val DEFAULT_BLOCK_COMMENT = "MIKROTEK_DEFAULT_BLOCK"
    const val PAUSE_COMMENT_TAG = "MIKROTEK_PAUSE"

    fun buildSnapshot(
        leases: List<DhcpLease>,
        addressLists: List<AddressListEntry>,
        queues: List<SimpleQueueEntry>,
        firewallRules: List<FirewallRule>,
        activeRoute: ActiveRoute,
        connectedHost: String,
        deviceTypesByMac: Map<String, DeviceType> = emptyMap(),
        pendingFirstSeenByMac: Map<String, Long> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis(),
        neighbors: List<NeighborEntry> = emptyList(),
        onlineVendorsByOui: Map<String, String> = emptyMap(),
        natRules: List<NatRule> = emptyList(),
        knownDevicesByMac: Map<String, KnownDeviceRecord> = emptyMap(),
        deviceCategoriesByMac: Map<String, String> = emptyMap()
    ): RouterSnapshot {
        val approvedByIp = addressLists
            .filter { it.list == LIST_APPROVED && !it.disabled }
            .associateBy { it.address }

        val rejectedByIp = addressLists
            .filter { it.list == LIST_REJECTED && !it.disabled }
            .associateBy { it.address }

        val queueByIp = queues
            .filter { !it.disabled }
            .associateBy { it.target }

        val leaseByIp = leases
            .filter { !it.disabled }
            .associateBy { it.address }

        val neighborByMac = neighbors
            .filter { it.macAddress.isNotBlank() }
            .associateBy { it.macAddress.uppercase() }
        val neighborByIp = neighbors
            .filter { it.address.isNotBlank() }
            .associateBy { it.address }

        val allIps = LinkedHashSet<String>()
        leaseByIp.keys.forEach { allIps.add(it) }
        approvedByIp.keys.forEach { allIps.add(it) }
        rejectedByIp.keys.forEach { allIps.add(it) }

        val devices = allIps.map { ip ->
            val lease = leaseByIp[ip]
            val approved = approvedByIp[ip]
            val rejected = rejectedByIp[ip]
            val queue = queueByIp[ip]

            val isPaused = rejected != null && (rejected.timeout.isNotBlank() || rejected.comment.contains(PAUSE_COMMENT_TAG, ignoreCase = true))

            val status = when {
                rejected != null && !isPaused -> DeviceStatus.BLOCKED
                approved != null -> DeviceStatus.APPROVED
                rejected != null -> DeviceStatus.BLOCKED
                else -> DeviceStatus.PENDING
            }

            val nickname = Formatters.extractNickname(lease?.comment)
                .ifBlank { Formatters.extractNickname(queue?.comment?.substringBefore("quotaBytes=")) }
                .ifBlank { Formatters.extractNickname(approved?.comment) }
                .ifBlank { Formatters.extractNickname(rejected?.comment) }

            val isOnline = lease?.status.equals("bound", ignoreCase = true) ||
                (queue != null && (queue.downloadRateBps > 0L || queue.uploadRateBps > 0L))

            val mac = lease?.macAddress.orEmpty().uppercase()
            val quotaBytes = QuotaAndScheduleHelper.parseQuotaBytesFromComment(queue?.comment)
            val bedtime = QuotaAndScheduleHelper.parseBedtimeScheduleFromRules(mac, firewallRules)

            val neighbor = neighborByMac[mac] ?: neighborByIp[ip]
            val known = knownDevicesByMac[mac]
            val onlineVendor = OuiOnlineLookup.normalizeOui6(mac)?.let { onlineVendorsByOui[it] }
                ?: known?.vendor?.takeIf { it.isNotBlank() }
            val blockedApps = AppBlockCatalog.parseBlockedAppsForMac(mac, firewallRules)
            val safeDnsEnabled = SafeDnsAndWebBlock.parseSafeDnsEnabledForMac(mac, natRules, firewallRules)
            val customBlockedDomains = SafeDnsAndWebBlock.parseCustomBlockedDomainsForMac(mac, firewallRules)
            val resolvedCategoryId = deviceCategoriesByMac[mac] ?: known?.categoryId

            val identity = DeviceIdentifier.identify(
                mac = mac,
                hostName = lease?.hostName,
                classId = lease?.classId,
                nickname = nickname,
                savedType = deviceTypesByMac[mac] ?: known?.deviceType?.takeIf { it != DeviceType.OTHER },
                ip = ip,
                onlineVendorName = onlineVendor,
                neighbor = neighbor,
                knownExactModel = known?.exactModel,
                knownDiscoverySource = known?.discoverySource
            )

            val requestedAt = if (status == DeviceStatus.PENDING) {
                pendingFirstSeenByMac[mac]
                    ?: TimestampFormatter.parseLastSeenDurationMillis(lease?.lastSeen, nowMillis)
                    ?: nowMillis
            } else null

            val approvedAt = if (approved != null) {
                TimestampFormatter.resolveEntryTimestamp(approved.comment, approved.creationTime, nowMillis)
            } else null

            val blockedAt = if (rejected != null && !isPaused) {
                TimestampFormatter.resolveEntryTimestamp(rejected.comment, rejected.creationTime, nowMillis)
            } else null

            NetworkDevice(
                ip = ip,
                macAddress = mac,
                hostName = lease?.hostName.orEmpty(),
                nickname = nickname,
                status = status,
                isOnline = isOnline,
                lastSeen = lease?.lastSeen.orEmpty(),
                isStaticLease = lease != null && !lease.dynamic,
                leaseId = lease?.id?.takeIf { it.isNotBlank() },
                approvedListId = approved?.id?.takeIf { it.isNotBlank() },
                rejectedListId = rejected?.id?.takeIf { it.isNotBlank() },
                queueId = queue?.id?.takeIf { it.isNotBlank() },
                downloadBytes = queue?.downloadBytes ?: 0L,
                uploadBytes = queue?.uploadBytes ?: 0L,
                downloadRateBps = queue?.downloadRateBps ?: 0L,
                uploadRateBps = queue?.uploadRateBps ?: 0L,
                maxLimit = queue?.maxLimit ?: "0/0",
                quotaBytes = quotaBytes,
                isPaused = isPaused,
                pauseTimeout = rejected?.timeout.orEmpty(),
                bedtimeSchedule = bedtime,
                deviceType = identity.deviceType,
                vendorName = identity.vendorName,
                osHint = identity.osHint,
                isRandomizedMac = identity.isRandomizedMac,
                resolvedName = identity.displayName.ifBlank { known?.name.orEmpty() },
                requestedAtMillis = requestedAt,
                approvedAtMillis = approvedAt,
                blockedAtMillis = blockedAt,
                blockedApps = blockedApps,
                recommendedNameAr = identity.recommendedNameAr,
                recommendedNameEn = identity.recommendedNameEn,
                recommendationReason = identity.recommendationReason,
                neighborHint = identity.neighborHint,
                categoryId = resolvedCategoryId,
                safeDnsEnabled = safeDnsEnabled,
                customBlockedDomains = customBlockedDomains,
                exactModel = identity.exactModel,
                discoverySource = identity.discoverySource,
                dhcpClassId = lease?.classId.orEmpty(),
                dhcpClientId = lease?.clientId.orEmpty(),
                dhcpServer = lease?.server.orEmpty()
            )
        }.sortedWith(
            compareBy<NetworkDevice> {
                when (it.status) {
                    DeviceStatus.PENDING -> 0
                    DeviceStatus.APPROVED -> 1
                    DeviceStatus.BLOCKED -> 2
                }
            }.thenByDescending { it.totalBytes }
        )

        val defaultBlockRule = firewallRules.firstOrNull {
            it.comment.contains(DEFAULT_BLOCK_COMMENT, ignoreCase = true)
        }

        return RouterSnapshot(
            devices = devices,
            defaultBlockRuleId = defaultBlockRule?.id,
            defaultBlockEnabled = defaultBlockRule != null && !defaultBlockRule.disabled,
            activeRoute = activeRoute,
            connectedHost = connectedHost,
            homeWideSafeDnsEnabled = SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(natRules, firewallRules)
        )
    }
}
