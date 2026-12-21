package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.util.QuotaAndScheduleHelper
import com.cairocoder.mikrotekmanager.util.TimestampFormatter
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.RouterSnapshot
import com.cairocoder.mikrotekmanager.network.DemoMikroTikClient
import com.cairocoder.mikrotekmanager.network.MikroTikClient
import com.cairocoder.mikrotekmanager.network.RouterOsNativeClient
import com.cairocoder.mikrotekmanager.network.RouterOsRestClient

class MikroTikRepository(
    private val clientFactory: (RouterSettings, String, Long) -> MikroTikClient = ::defaultBuildClient
) {

    private val demoClient = DemoMikroTikClient()

    private data class ResolvedClient(
        val client: MikroTikClient,
        val route: ActiveRoute,
        val host: String
    )

    companion object {
        fun defaultBuildClient(settings: RouterSettings, host: String, timeoutSec: Long): MikroTikClient {
            return when (settings.protocol) {
                RouterProtocol.REST_V7 -> RouterOsRestClient(
                    host = host,
                    port = settings.port,
                    username = settings.username,
                    password = settings.password,
                    useTls = settings.useTls,
                    timeoutSeconds = timeoutSec
                )
                RouterProtocol.NATIVE_API -> RouterOsNativeClient(
                    host = host,
                    port = settings.port,
                    username = settings.username,
                    password = settings.password,
                    useTls = settings.useTls,
                    timeoutMs = (timeoutSec * 1000L).toInt()
                )
            }
        }

        fun resolveCandidates(
            settings: RouterSettings,
            preferVpn: Boolean = false
        ): List<Pair<ActiveRoute, String>> {
            return when (settings.connectionMode) {
                ConnectionMode.LOCAL -> listOf(ActiveRoute.LOCAL to settings.localHost.trim())
                ConnectionMode.WIREGUARD -> listOf(ActiveRoute.WIREGUARD to settings.wireguardHost.trim())
                ConnectionMode.AUTO -> if (preferVpn) {
                    // Built-in VPN is connected: LAN IP is reachable through the tunnel,
                    // so try the VPN address first and report the route as VPN.
                    listOf(
                        ActiveRoute.WIREGUARD to settings.wireguardHost.trim(),
                        ActiveRoute.LOCAL to settings.localHost.trim()
                    )
                } else {
                    listOf(
                        ActiveRoute.LOCAL to settings.localHost.trim(),
                        ActiveRoute.WIREGUARD to settings.wireguardHost.trim()
                    )
                }
            }.filter { it.second.isNotBlank() }.distinctBy { it.second }
        }
    }

    /**
     * Fast 2-second LAN probe used by Auto-Detect to check whether the phone is on home Wi-Fi.
     */
    suspend fun probeLocalReachable(settings: RouterSettings): Boolean {
        if (settings.demoMode) return true
        val localHost = settings.localHost.trim()
        if (localHost.isBlank() || settings.password.isBlank()) return false
        return runCatching {
            val client = clientFactory(settings, localHost, 2L)
            client.getRouterInfo()
            true
        }.getOrDefault(false)
    }

    private suspend fun <T> runWithActiveClient(
        settings: RouterSettings,
        preferVpn: Boolean = false,
        action: suspend (ResolvedClient) -> T
    ): T {
        if (settings.demoMode) {
            return action(ResolvedClient(demoClient, ActiveRoute.DEMO, "Demo hEX RB750Gr3"))
        }

        if (settings.password.isBlank()) {
            val user = settings.username.ifBlank { "mikrotek_app" }
            throw IllegalStateException("من فضلك افتح الإعدادات وأدخل كلمة مرور المستخدم $user للاتصال بالراوتر")
        }

        val candidates = resolveCandidates(settings, preferVpn)
        if (candidates.isEmpty()) {
            throw IllegalStateException("من فضلك أدخل عنوان IP الراوتر في الإعدادات")
        }

        var lastError: Throwable? = null
        for ((index, candidate) in candidates.withIndex()) {
            val (route, host) = candidate
            val timeoutSec = if (settings.connectionMode == ConnectionMode.AUTO && index == 0) 2L else 7L
            val client = clientFactory(settings, host, timeoutSec)
            try {
                return action(ResolvedClient(client, route, host))
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("تعذر الاتصال بالراوتر")
    }

    suspend fun testConnection(settings: RouterSettings, preferVpn: Boolean = false): RouterInfo {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            resolved.client.getRouterInfo().copy(
                connectedHost = resolved.host,
                activeRoute = resolved.route
            )
        }
    }

    fun evictConnectionPools() {
        RouterOsRestClient.evictAllConnectionPools()
    }

    suspend fun fetchSnapshot(
        settings: RouterSettings,
        preferVpn: Boolean = false,
        deviceTypesByMac: Map<String, DeviceType> = emptyMap(),
        pendingFirstSeenByMac: Map<String, Long> = emptyMap()
    ): RouterSnapshot {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val leases = resolved.client.getDhcpLeases()
            val lists = resolved.client.getAddressLists()
            val queues = resolved.client.getSimpleQueues()
            val rules = resolved.client.getFirewallRules()
            DeviceAggregator.buildSnapshot(
                leases = leases,
                addressLists = lists,
                queues = queues,
                firewallRules = rules,
                activeRoute = resolved.route,
                connectedHost = resolved.host,
                deviceTypesByMac = deviceTypesByMac,
                pendingFirstSeenByMac = pendingFirstSeenByMac
            )
        }
    }

    suspend fun approveDevice(settings: RouterSettings, device: NetworkDevice) {
        runWithActiveClient(settings) { resolved ->
            val client = resolved.client
            if (!device.isStaticLease && !device.leaseId.isNullOrBlank()) {
                runCatching { client.makeLeaseStatic(device.leaseId) }
            }
            if (!device.rejectedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.rejectedListId) }
            }
            val label = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
            val comment = if (device.macAddress.isNotBlank()) device.macAddress + " | " + label else label
            if (device.approvedListId.isNullOrBlank()) {
                client.addAddressListEntry(
                    DeviceAggregator.LIST_APPROVED,
                    device.ip,
                    TimestampFormatter.appendTimestampTag(comment)
                )
            }
            if (device.queueId.isNullOrBlank()) {
                runCatching {
                    client.addSimpleQueue(
                        name = "dev-" + device.ip,
                        target = device.ip + "/32",
                        maxLimit = "0/0",
                        comment = comment
                    )
                }
            }
        }
    }

    suspend fun rejectDevice(settings: RouterSettings, device: NetworkDevice) {
        runWithActiveClient(settings) { resolved ->
            val client = resolved.client
            if (!device.approvedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.approvedListId) }
            }
            val label = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
            val comment = if (device.macAddress.isNotBlank()) device.macAddress + " | " + label else label
            if (device.rejectedListId.isNullOrBlank()) {
                client.addAddressListEntry(
                    DeviceAggregator.LIST_REJECTED,
                    device.ip,
                    TimestampFormatter.appendTimestampTag(comment)
                )
            }
        }
    }

    suspend fun renameDevice(settings: RouterSettings, device: NetworkDevice, newNickname: String) {
        val clean = newNickname.trim()
        runWithActiveClient(settings) { resolved ->
            val client = resolved.client
            if (!device.leaseId.isNullOrBlank()) {
                if (!device.isStaticLease) {
                    runCatching { client.makeLeaseStatic(device.leaseId) }
                }
                client.updateLeaseComment(device.leaseId, clean)
            }
            if (!device.queueId.isNullOrBlank()) {
                val queueComment = if (device.macAddress.isNotBlank()) device.macAddress + " | " + clean else clean
                runCatching { client.updateSimpleQueue(device.queueId, comment = queueComment) }
            }
        }
    }

    suspend fun setSpeedLimit(settings: RouterSettings, device: NetworkDevice, maxLimit: String) {
        runWithActiveClient(settings) { resolved ->
            val client = resolved.client
            if (!device.queueId.isNullOrBlank()) {
                client.updateSimpleQueue(device.queueId, maxLimit = maxLimit)
            } else {
                val label = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
                val comment = if (device.macAddress.isNotBlank()) device.macAddress + " | " + label else label
                client.addSimpleQueue(
                    name = "dev-" + device.ip,
                    target = device.ip + "/32",
                    maxLimit = maxLimit,
                    comment = comment
                )
            }
        }
    }

    suspend fun resetDeviceCounters(settings: RouterSettings, device: NetworkDevice) {
        if (device.queueId.isNullOrBlank()) return
        runWithActiveClient(settings) { resolved ->
            resolved.client.resetSimpleQueueCounters(device.queueId)
        }
    }

    suspend fun setDefaultBlockEnabled(settings: RouterSettings, ruleId: String, enabled: Boolean) {
        runWithActiveClient(settings) { resolved ->
            resolved.client.setFirewallRuleDisabled(ruleId, disabled = !enabled)
        }
    }

    suspend fun setDataQuota(settings: RouterSettings, device: NetworkDevice, quotaBytes: Long, preferVpn: Boolean = false) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val baseLabel = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
            val baseComment = if (device.macAddress.isNotBlank()) "${device.macAddress} | $baseLabel" else baseLabel
            val comment = QuotaAndScheduleHelper.withQuotaInComment(baseComment, quotaBytes)
            val queueName = QuotaAndScheduleHelper.queueNameForDevice(device.macAddress, device.ip)

            if (!device.queueId.isNullOrBlank()) {
                client.updateSimpleQueue(device.queueId, comment = comment)
            } else {
                client.addSimpleQueue(
                    name = queueName,
                    target = device.ip + "/32",
                    maxLimit = "0/0",
                    comment = comment
                )
            }
            if (quotaBytes > 0L) {
                runCatching {
                    client.ensureQuotaEnforcerScheduler(
                        name = QuotaAndScheduleHelper.QUOTA_SCHEDULER_NAME,
                        interval = "1m",
                        scriptSource = QuotaAndScheduleHelper.buildQuotaEnforcerScript()
                    )
                }
            }
        }
    }

    suspend fun resetDataQuota(settings: RouterSettings, device: NetworkDevice, preferVpn: Boolean = false) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            if (!device.queueId.isNullOrBlank()) {
                client.resetSimpleQueueCounters(device.queueId)
            }
            if (!device.rejectedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.rejectedListId) }
            }
        }
    }

    suspend fun pauseDevice(settings: RouterSettings, device: NetworkDevice, timeout: String, preferVpn: Boolean = false) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            if (!device.rejectedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.rejectedListId) }
            }
            val label = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
            val comment = "${DeviceAggregator.PAUSE_COMMENT_TAG} | $label"
            client.addAddressListEntryWithTimeout(DeviceAggregator.LIST_REJECTED, device.ip, comment, timeout)
        }
    }

    suspend fun resumeDevice(settings: RouterSettings, device: NetworkDevice, preferVpn: Boolean = false) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            if (!device.rejectedListId.isNullOrBlank()) {
                client.removeAddressListEntry(device.rejectedListId)
            }
        }
    }

    suspend fun setBedtimeSchedule(settings: RouterSettings, device: NetworkDevice, startTime: String, endTime: String, preferVpn: Boolean = false) {
        if (device.macAddress.isBlank()) {
            throw IllegalStateException("MAC address required for Bedtime Schedule")
        }
        val windows = QuotaAndScheduleHelper.buildBedtimeTimeWindows(startTime, endTime)
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val prefix = QuotaAndScheduleHelper.schedulePrefixForMac(device.macAddress)
            val existing = client.getFirewallRules().filter { it.comment.startsWith(prefix, ignoreCase = true) }
            existing.forEach { runCatching { client.removeFirewallFilterRule(it.id) } }

            windows.forEachIndexed { idx, timeWindow ->
                val comment = QuotaAndScheduleHelper.scheduleCommentForMac(device.macAddress, startTime, endTime, idx + 1)
                client.addFirewallFilterRule(
                    chain = "forward",
                    action = "drop",
                    srcMacAddress = device.macAddress,
                    time = timeWindow,
                    comment = comment
                )
            }
        }
    }

    suspend fun removeBedtimeSchedule(settings: RouterSettings, device: NetworkDevice, preferVpn: Boolean = false) {
        if (device.macAddress.isBlank()) return
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val prefix = QuotaAndScheduleHelper.schedulePrefixForMac(device.macAddress)
            val existing = client.getFirewallRules().filter { it.comment.startsWith(prefix, ignoreCase = true) }
            existing.forEach { runCatching { client.removeFirewallFilterRule(it.id) } }
        }
    }
}
