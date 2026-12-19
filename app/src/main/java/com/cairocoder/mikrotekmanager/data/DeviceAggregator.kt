package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterSnapshot
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.util.Formatters

object DeviceAggregator {

    const val LIST_APPROVED = "approved_devices"
    const val LIST_REJECTED = "rejected_devices"
    const val DEFAULT_BLOCK_COMMENT = "MIKROTEK_DEFAULT_BLOCK"

    fun buildSnapshot(
        leases: List<DhcpLease>,
        addressLists: List<AddressListEntry>,
        queues: List<SimpleQueueEntry>,
        firewallRules: List<FirewallRule>,
        activeRoute: ActiveRoute,
        connectedHost: String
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

        val allIps = LinkedHashSet<String>()
        leaseByIp.keys.forEach { allIps.add(it) }
        approvedByIp.keys.forEach { allIps.add(it) }
        rejectedByIp.keys.forEach { allIps.add(it) }

        val devices = allIps.map { ip ->
            val lease = leaseByIp[ip]
            val approved = approvedByIp[ip]
            val rejected = rejectedByIp[ip]
            val queue = queueByIp[ip]

            val status = when {
                rejected != null -> DeviceStatus.BLOCKED
                approved != null -> DeviceStatus.APPROVED
                else -> DeviceStatus.PENDING
            }

            val nickname = Formatters.extractNickname(lease?.comment)
                .ifBlank { Formatters.extractNickname(queue?.comment) }
                .ifBlank { Formatters.extractNickname(approved?.comment) }
                .ifBlank { Formatters.extractNickname(rejected?.comment) }

            val isOnline = lease?.status.equals("bound", ignoreCase = true) ||
                (queue != null && (queue.downloadRateBps > 0L || queue.uploadRateBps > 0L))

            NetworkDevice(
                ip = ip,
                macAddress = lease?.macAddress.orEmpty(),
                hostName = lease?.hostName.orEmpty(),
                nickname = nickname,
                status = status,
                isOnline = isOnline,
                lastSeen = lease?.lastSeen.orEmpty(),
                isStaticLease = lease != null && !lease.dynamic,
                leaseId = lease?.id,
                approvedListId = approved?.id,
                rejectedListId = rejected?.id,
                queueId = queue?.id,
                downloadBytes = queue?.downloadBytes ?: 0L,
                uploadBytes = queue?.uploadBytes ?: 0L,
                downloadRateBps = queue?.downloadRateBps ?: 0L,
                uploadRateBps = queue?.uploadRateBps ?: 0L,
                maxLimit = queue?.maxLimit ?: "0/0"
            )
        }

        val defaultBlockRule = firewallRules.firstOrNull {
            it.comment.contains(DEFAULT_BLOCK_COMMENT, ignoreCase = true)
        }

        return RouterSnapshot(
            devices = devices,
            defaultBlockRuleId = defaultBlockRule?.id,
            defaultBlockEnabled = defaultBlockRule != null && !defaultBlockRule.disabled,
            activeRoute = activeRoute,
            connectedHost = connectedHost
        )
    }
}
