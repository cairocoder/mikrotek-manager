package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.util.QuotaAndScheduleHelper
import com.cairocoder.mikrotekmanager.util.TimestampFormatter
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.DnsCacheEntry
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.RouterHardwareIdentity
import com.cairocoder.mikrotekmanager.model.TrafficFlowStatus
import com.cairocoder.mikrotekmanager.model.RouterSnapshot
import com.cairocoder.mikrotekmanager.network.DemoMikroTikClient
import com.cairocoder.mikrotekmanager.network.MikroTikClient
import com.cairocoder.mikrotekmanager.network.RouterOsNativeClient
import com.cairocoder.mikrotekmanager.network.RouterOsRestClient
import kotlinx.coroutines.delay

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
        const val USAGE_COLLECTOR_SCHEDULER = "mikrotek_usage_collector"
        const val USAGE_DB_SCRIPT = "mikrotek_usage_db"
        const val RAW_REJECTED_SRC_COMMENT = "mikroguard:raw:rejected:src"
        const val RAW_REJECTED_DST_COMMENT = "mikroguard:raw:rejected:dst"
        const val FILTER_REJECTED_SRC_COMMENT = "mikroguard:filter:rejected:src"
        const val FILTER_REJECTED_DST_COMMENT = "mikroguard:filter:rejected:dst"

        fun buildRouterUsageCollectorScript(): String {
            val d = '$'
            return """
                :local rawDate [/system clock get date]
                :local today ""
                :if ([:find ${d}rawDate "-"] = 4) do={
                    :set today ${d}rawDate
                } else={
                    :local mStr [:pick ${d}rawDate 0 3]
                    :local dStr [:pick ${d}rawDate 4 6]
                    :local yStr [:pick ${d}rawDate 7 11]
                    :local months {"jan"="01";"feb"="02";"mar"="03";"apr"="04";"may"="05";"jun"="06";"jul"="07";"aug"="08";"sep"="09";"oct"="10";"nov"="11";"dec"="12"}
                    :local mNum (${d}months->${d}mStr)
                    :set today (${d}yStr . "-" . ${d}mNum . "-" . ${d}dStr)
                }
                :local dbName "mikrotek_usage_db"
                :local curSrc ""
                :if ([:len [/system script find name=${d}dbName]] > 0) do={
                    :set curSrc [/system script get [find name=${d}dbName] source]
                }
                :local kept ""
                :local lineCount 0
                :local pos 0
                :local srcLen [:len ${d}curSrc]
                :while (${d}pos < ${d}srcLen) do={
                    :local nl [:find ${d}curSrc "\n" ${d}pos]
                    :local line ""
                    :if ([:typeof ${d}nl] = "num") do={
                        :set line [:pick ${d}curSrc ${d}pos ${d}nl]
                        :set pos (${d}nl + 1)
                    } else={
                        :set line [:pick ${d}curSrc ${d}pos ${d}srcLen]
                        :set pos ${d}srcLen
                    }
                    :if ([:len ${d}line] > 12 && [:pick ${d}line 0 10] != ${d}today && ${d}lineCount < 450) do={
                        :set kept (${d}kept . ${d}line . "\n")
                        :set lineCount (${d}lineCount + 1)
                    }
                }
                :local out (${d}kept)
                :foreach q in=[/queue simple find where disabled=no] do={
                    :local tgt [/queue simple get ${d}q target]
                    :local sl [:find ${d}tgt "/"]
                    :local ip ${d}tgt
                    :if ([:typeof ${d}sl] = "num") do={ :set ip [:pick ${d}tgt 0 ${d}sl] }
                    :local bStr [/queue simple get ${d}q bytes]
                    :local bSl [:find ${d}bStr "/"]
                    :if ([:typeof ${d}bSl] = "num") do={
                        :local upB [:tonum [:pick ${d}bStr 0 ${d}bSl]]
                        :local dnB [:tonum [:pick ${d}bStr (${d}bSl + 1) [:len ${d}bStr]]]
                        :if (${d}dnB > 0 || ${d}upB > 0) do={
                            :set out (${d}out . ${d}today . "|" . ${d}ip . "|" . ${d}dnB . "|" . ${d}upB . "\n")
                        }
                    }
                }
                :if ([:len [/system script find name=${d}dbName]] > 0) do={
                    /system script set [find name=${d}dbName] source=${d}out
                } else={
                    /system script add name=${d}dbName source=${d}out comment="Mikrotek Manager 24/7 Usage DB"
                }
            """.trimIndent()
        }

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
        pendingFirstSeenByMac: Map<String, Long> = emptyMap(),
        onlineVendorsByOui: Map<String, String> = emptyMap(),
        knownDevicesByMac: Map<String, KnownDeviceRecord> = emptyMap(),
        deviceCategoriesByMac: Map<String, String> = emptyMap()
    ): RouterSnapshot {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val leases = resolved.client.getDhcpLeases()
            val lists = resolved.client.getAddressLists()
            val queues = resolved.client.getSimpleQueues()
            val rules = resolved.client.getFirewallRules()
            val neighbors = runCatching { resolved.client.getNeighbors() }.getOrDefault(emptyList())
            val natRules = runCatching { resolved.client.getNatRules() }.getOrDefault(emptyList())
            DeviceAggregator.buildSnapshot(
                leases = leases,
                addressLists = lists,
                queues = queues,
                firewallRules = rules,
                activeRoute = resolved.route,
                connectedHost = resolved.host,
                deviceTypesByMac = deviceTypesByMac,
                pendingFirstSeenByMac = pendingFirstSeenByMac,
                neighbors = neighbors,
                onlineVendorsByOui = onlineVendorsByOui,
                natRules = natRules,
                knownDevicesByMac = knownDevicesByMac,
                deviceCategoriesByMac = deviceCategoriesByMac
            )
        }
    }

    private fun logWarn(msg: String, err: Throwable? = null) {
        runCatching {
            if (err != null) android.util.Log.w("MikroGuard-Repo", "$msg: ${err.message}", err)
            else android.util.Log.w("MikroGuard-Repo", msg)
        }
    }

    private suspend fun resolveTargetIpsAndLease(
        client: MikroTikClient,
        device: NetworkDevice
    ): Pair<List<String>, String?> {
        val ips = LinkedHashSet<String>()
        if (device.ip.isNotBlank()) ips.add(device.ip.trim())
        var resolvedLeaseId = device.leaseId?.takeIf { it.isNotBlank() }
        if (device.macAddress.isNotBlank()) {
            val normMac = AppBlockCatalog.normalizeMacUpper(device.macAddress)
            val leases = runCatching { client.getDhcpLeases() }.getOrDefault(emptyList())
            val liveLease = leases.firstOrNull {
                it.macAddress.isNotBlank() && AppBlockCatalog.normalizeMacUpper(it.macAddress) == normMac
            }
            if (liveLease != null) {
                if (liveLease.address.isNotBlank()) ips.add(liveLease.address.trim())
                if (resolvedLeaseId.isNullOrBlank() && liveLease.id.isNotBlank()) {
                    resolvedLeaseId = liveLease.id
                }
            }
        }
        return ips.toList() to resolvedLeaseId
    }

    private suspend fun flushConnectionsTwice(client: MikroTikClient, ips: Collection<String>) {
        val unique = ips.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return
        for (ip in unique) {
            runCatching { client.removeFirewallConnectionsForIp(ip) }
                .onFailure { logWarn("removeFirewallConnectionsForIp($ip) sweep 1 failed", it) }
            runCatching { client.removeIpv6FirewallConnectionsForIp(ip) }
        }
        delay(350L)
        for (ip in unique) {
            runCatching { client.removeFirewallConnectionsForIp(ip) }
                .onFailure { logWarn("removeFirewallConnectionsForIp($ip) sweep 2 failed", it) }
            runCatching { client.removeIpv6FirewallConnectionsForIp(ip) }
        }
    }

    private suspend fun removePerDeviceMacRawRules(client: MikroTikClient, macAddress: String) {
        if (macAddress.isBlank()) return
        val tag = AppBlockCatalog.blockMacCommentTag(macAddress)
        runCatching {
            val rawRules = client.getFirewallRawRules()
            rawRules.filter { it.comment.equals(tag, ignoreCase = true) }.forEach { r ->
                runCatching { client.removeFirewallRawRule(r.id) }
            }
        }.onFailure { logWarn("removePerDeviceMacRawRules IPv4 failed", it) }
        runCatching {
            val v6Rules = client.getIpv6FirewallRawRules()
            v6Rules.filter { it.comment.equals(tag, ignoreCase = true) }.forEach { r ->
                runCatching { client.removeIpv6FirewallRawRule(r.id) }
            }
        }.onFailure { logWarn("removePerDeviceMacRawRules IPv6 failed", it) }
    }

    private suspend fun ensurePerDeviceMacRawDrop(client: MikroTikClient, macAddress: String) {
        if (macAddress.isBlank()) return
        val normMac = AppBlockCatalog.normalizeMacUpper(macAddress)
        val tag = AppBlockCatalog.blockMacCommentTag(normMac)
        runCatching {
            val rawRules = client.getFirewallRawRules()
            val already = rawRules.any { !it.disabled && it.comment.equals(tag, ignoreCase = true) }
            if (!already) {
                val topId = AppBlockCatalog.findFirstRawPreroutingRuleId(rawRules)
                client.addFirewallRawDropMacRule(
                    chain = "prerouting",
                    srcMacAddress = normMac,
                    comment = tag,
                    placeBeforeId = topId
                )
            }
        }.onFailure { logWarn("ensurePerDeviceMacRawDrop IPv4 failed for $normMac", it) }
        runCatching {
            val v6Rules = client.getIpv6FirewallRawRules()
            val alreadyV6 = v6Rules.any { !it.disabled && it.comment.equals(tag, ignoreCase = true) }
            if (!alreadyV6) {
                val topV6Id = AppBlockCatalog.findFirstRawPreroutingRuleId(v6Rules)
                client.addIpv6FirewallRawDropMacRule(
                    chain = "prerouting",
                    srcMacAddress = normMac,
                    comment = tag,
                    placeBeforeId = topV6Id
                )
            }
        }.onFailure { logWarn("ensurePerDeviceMacRawDrop IPv6 failed for $normMac", it) }
    }

    suspend fun approveDevice(settings: RouterSettings, device: NetworkDevice) {
        runWithActiveClient(settings) { resolved ->
            val client = resolved.client
            val (targetIps, leaseId) = resolveTargetIpsAndLease(client, device)
            if (!device.isStaticLease && !leaseId.isNullOrBlank()) {
                runCatching { client.makeLeaseStatic(leaseId) }
            }
            if (!leaseId.isNullOrBlank()) {
                runCatching { client.setLeaseBlockAccess(leaseId, false) }
                    .onFailure { logWarn("setLeaseBlockAccess(false) failed", it) }
            }
            if (!device.rejectedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.rejectedListId) }
            }
            // Also clean up any other rejected_devices entries for the device's IP(s)
            runCatching {
                val ipSet = targetIps.toSet()
                client.getAddressLists()
                    .filter { it.list == DeviceAggregator.LIST_REJECTED && it.address in ipSet && it.id != device.rejectedListId }
                    .forEach { entry -> runCatching { client.removeAddressListEntry(entry.id) } }
            }
            // Remove any per-device IPv4/IPv6 MAC raw drop rules
            removePerDeviceMacRawRules(client, device.macAddress)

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

    /**
     * Guarantees that any IP in `rejected_devices` (Block Device, Pause Internet, Data Quota)
     * is dropped IMMEDIATELY — even when FastTrack is active and connections are already established:
     * 1. `/ip/firewall/raw` `prerouting` drop rules for BOTH `src-address-list` and `dst-address-list`
     *    (executes BEFORE connection tracking, BEFORE FastTrack, and BEFORE `established,related`).
     * 2. `/ip/firewall/filter` `forward` drop rules for BOTH `src-address-list` and `dst-address-list`
     *    placed at the VERY TOP of `forward` (skipping dynamic FastTrack dummy rules) as defense-in-depth.
     */
    private suspend fun ensureRejectedDevicesEnforced(client: MikroTikClient) {
        runCatching {
            val rawRules = client.getFirewallRawRules()
            val rawTopId = AppBlockCatalog.findFirstRawPreroutingRuleId(rawRules)
            val hasRawSrc = rawRules.any {
                !it.disabled && it.comment.equals(RAW_REJECTED_SRC_COMMENT, ignoreCase = true)
            }
            if (!hasRawSrc) {
                client.addFirewallRawDropAddressListRule(
                    chain = "prerouting",
                    listField = "src-address-list",
                    listName = DeviceAggregator.LIST_REJECTED,
                    comment = RAW_REJECTED_SRC_COMMENT,
                    placeBeforeId = rawTopId
                )
            }
            val hasRawDst = rawRules.any {
                !it.disabled && it.comment.equals(RAW_REJECTED_DST_COMMENT, ignoreCase = true)
            }
            if (!hasRawDst) {
                client.addFirewallRawDropAddressListRule(
                    chain = "prerouting",
                    listField = "dst-address-list",
                    listName = DeviceAggregator.LIST_REJECTED,
                    comment = RAW_REJECTED_DST_COMMENT,
                    placeBeforeId = rawTopId
                )
            }
        }.onFailure { logWarn("ensureRejectedDevicesEnforced raw rules failed", it) }

        runCatching {
            val filterRules = client.getFirewallRules()
            val staticForwardRules = filterRules.filter {
                it.chain.equals("forward", ignoreCase = true) && !it.dynamic &&
                    !it.comment.contains("special dummy rule", ignoreCase = true)
            }
            val fasttrackOrEstIdx = staticForwardRules.indexOfFirst { r ->
                val state = r.connectionState.lowercase()
                val c = r.comment.lowercase()
                r.action.equals("fasttrack-connection", ignoreCase = true) ||
                    state.contains("established") || c.contains("established") || c.contains("fasttrack")
            }
            val existingSrcDropIdx = staticForwardRules.indexOfFirst { r ->
                !r.disabled &&
                    r.action.equals("drop", ignoreCase = true) &&
                    (r.comment.equals(FILTER_REJECTED_SRC_COMMENT, ignoreCase = true) ||
                        r.srcAddressList.equals(DeviceAggregator.LIST_REJECTED, ignoreCase = true))
            }
            val srcAboveFasttrack = existingSrcDropIdx >= 0 &&
                (fasttrackOrEstIdx < 0 || existingSrcDropIdx < fasttrackOrEstIdx)
            val topId = AppBlockCatalog.findPlaceBeforeRuleId(filterRules)
            if (!srcAboveFasttrack) {
                client.addFirewallFilterDropAddressListRule(
                    listField = "src-address-list",
                    listName = DeviceAggregator.LIST_REJECTED,
                    comment = FILTER_REJECTED_SRC_COMMENT,
                    placeBeforeId = topId
                )
            }
            val existingDstDropIdx = staticForwardRules.indexOfFirst { r ->
                !r.disabled &&
                    r.action.equals("drop", ignoreCase = true) &&
                    (r.comment.equals(FILTER_REJECTED_DST_COMMENT, ignoreCase = true) ||
                        r.dstAddressList.equals(DeviceAggregator.LIST_REJECTED, ignoreCase = true))
            }
            val dstAboveFasttrack = existingDstDropIdx >= 0 &&
                (fasttrackOrEstIdx < 0 || existingDstDropIdx < fasttrackOrEstIdx)
            if (!dstAboveFasttrack) {
                client.addFirewallFilterDropAddressListRule(
                    listField = "dst-address-list",
                    listName = DeviceAggregator.LIST_REJECTED,
                    comment = FILTER_REJECTED_DST_COMMENT,
                    placeBeforeId = topId
                )
            }
        }.onFailure { logWarn("ensureRejectedDevicesEnforced filter rules failed", it) }
    }

    suspend fun rejectDevice(settings: RouterSettings, device: NetworkDevice) {
        runWithActiveClient(settings) { resolved ->
            val client = resolved.client
            val (targetIps, leaseId) = resolveTargetIpsAndLease(client, device)
            val ipSet = targetIps.toSet()

            if (!device.approvedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.approvedListId) }
            }
            val existingLists = runCatching { client.getAddressLists() }.getOrDefault(emptyList())
            existingLists
                .filter { it.list == DeviceAggregator.LIST_APPROVED && it.address in ipSet && it.id != device.approvedListId }
                .forEach { entry -> runCatching { client.removeAddressListEntry(entry.id) } }

            // Remove any stale/timed rejected_devices entries for these IPs before adding a permanent entry
            existingLists
                .filter { it.list == DeviceAggregator.LIST_REJECTED && it.address in ipSet }
                .forEach { entry -> runCatching { client.removeAddressListEntry(entry.id) } }

            val label = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
            val comment = if (device.macAddress.isNotBlank()) device.macAddress + " | " + label else label
            val stampedComment = TimestampFormatter.appendTimestampTag(comment)
            for (ip in targetIps) {
                runCatching {
                    client.addAddressListEntry(DeviceAggregator.LIST_REJECTED, ip, stampedComment)
                }.onFailure { logWarn("addAddressListEntry(rejected_devices, $ip) failed", it) }
            }

            ensureRejectedDevicesEnforced(client)
            ensurePerDeviceMacRawDrop(client, device.macAddress)
            if (!leaseId.isNullOrBlank()) {
                runCatching { client.setLeaseBlockAccess(leaseId, true) }
                    .onFailure { logWarn("setLeaseBlockAccess(true) failed", it) }
            }
            flushConnectionsTwice(client, targetIps)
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
                ensureRejectedDevicesEnforced(client)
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
            val (targetIps, _) = resolveTargetIpsAndLease(client, device)
            val ipSet = targetIps.toSet()

            if (!device.rejectedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.rejectedListId) }
            }
            // Remove any existing rejected_devices entry for this IP so addAddressListEntryWithTimeout never fails with duplicate entry
            runCatching {
                client.getAddressLists()
                    .filter { it.list == DeviceAggregator.LIST_REJECTED && it.address in ipSet && it.id != device.rejectedListId }
                    .forEach { entry -> runCatching { client.removeAddressListEntry(entry.id) } }
            }
            val label = device.nickname.ifBlank { device.hostName.ifBlank { device.ip } }
            val comment = "${DeviceAggregator.PAUSE_COMMENT_TAG} | $label"
            for (ip in targetIps) {
                client.addAddressListEntryWithTimeout(DeviceAggregator.LIST_REJECTED, ip, comment, timeout)
            }
            ensureRejectedDevicesEnforced(client)
            flushConnectionsTwice(client, targetIps)
        }
    }

    suspend fun resumeDevice(settings: RouterSettings, device: NetworkDevice, preferVpn: Boolean = false) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val (targetIps, _) = resolveTargetIpsAndLease(client, device)
            val ipSet = targetIps.toSet()
            if (!device.rejectedListId.isNullOrBlank()) {
                runCatching { client.removeAddressListEntry(device.rejectedListId) }
            }
            runCatching {
                client.getAddressLists()
                    .filter { it.list == DeviceAggregator.LIST_REJECTED && it.address in ipSet && it.id != device.rejectedListId }
                    .forEach { entry -> runCatching { client.removeAddressListEntry(entry.id) } }
            }
            removePerDeviceMacRawRules(client, device.macAddress)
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
            val allRules = client.getFirewallRules()
            val existing = allRules.filter { it.comment.startsWith(prefix, ignoreCase = true) }
            val existingIds = existing.map { it.id }.toSet()
            existing.forEach { runCatching { client.removeFirewallFilterRule(it.id) } }
            val placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(allRules.filterNot { it.id in existingIds })

            windows.forEachIndexed { idx, timeWindow ->
                val comment = QuotaAndScheduleHelper.scheduleCommentForMac(device.macAddress, startTime, endTime, idx + 1)
                client.addFirewallFilterRule(
                    chain = "forward",
                    action = "drop",
                    srcMacAddress = device.macAddress,
                    time = timeWindow,
                    comment = comment,
                    placeBeforeId = placeBeforeId
                )
            }
        }
    }

    suspend fun isRouterUsageCollectorEnabled(settings: RouterSettings, preferVpn: Boolean = false): Boolean {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            resolved.client.hasSystemScheduler(USAGE_COLLECTOR_SCHEDULER)
        }
    }

    suspend fun installRouterUsageCollector(
        settings: RouterSettings,
        currentDevices: List<NetworkDevice> = emptyList(),
        preferVpn: Boolean = false
    ) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val existing = client.getSystemScriptSource(USAGE_DB_SCRIPT).orEmpty()
            val today = java.time.LocalDate.now().format(UsageHistoryStore.DATE_FMT)
            val seedLines = buildString {
                if (existing.isNotBlank()) {
                    append(existing.trimEnd()).append('\n')
                } else {
                    append("# Mikrotek Manager 24/7 Daily Usage DB (YYYY-MM-DD|IP|DOWN|UP)\n")
                    for (d in currentDevices) {
                        if (d.ip.isNotBlank() && (d.downloadBytes > 0L || d.uploadBytes > 0L)) {
                            append(today).append('|').append(d.ip).append('|')
                                .append(d.downloadBytes).append('|').append(d.uploadBytes).append('\n')
                        }
                    }
                }
            }
            client.upsertSystemScript(
                name = USAGE_DB_SCRIPT,
                source = seedLines,
                comment = "Mikrotek Manager 24/7 Usage DB"
            )
            client.ensureSystemScheduler(
                name = USAGE_COLLECTOR_SCHEDULER,
                interval = "1h",
                onEvent = buildRouterUsageCollectorScript(),
                comment = "Mikrotek Manager 24/7 Usage Collector"
            )
        }
    }

    suspend fun fetchRouterUsageDb(settings: RouterSettings, preferVpn: Boolean = false): List<RouterUsageRecord> {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val raw = resolved.client.getSystemScriptSource(USAGE_DB_SCRIPT)
            UsageHistoryStore.parseRouterUsageDb(raw)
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

    suspend fun toggleDeviceAppBlock(
        settings: RouterSettings,
        device: NetworkDevice,
        appId: String,
        block: Boolean,
        preferVpn: Boolean = false
    ) {
        toggleDeviceAppsBlock(settings, device, listOf(appId), block, preferVpn)
    }

    suspend fun toggleDeviceCategoryBlock(
        settings: RouterSettings,
        device: NetworkDevice,
        categoryId: String,
        block: Boolean,
        preferVpn: Boolean = false
    ) {
        val category = AppBlockCatalog.categoryById(categoryId) ?: return
        toggleDeviceAppsBlock(settings, device, category.appIds, block, preferVpn)
    }

    suspend fun toggleDeviceAppsBlock(
        settings: RouterSettings,
        device: NetworkDevice,
        appIds: List<String>,
        block: Boolean,
        preferVpn: Boolean = false
    ) {
        if (device.macAddress.isBlank() || device.ip.isBlank() || appIds.isEmpty()) return
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val rules = client.getFirewallRules()
            val quicTag = AppBlockCatalog.quicCommentTag(device.macAddress)
            val removedIds = HashSet<String>()

            if (block) {
                // Remove stale rules for the target apps AND any stale QUIC rule so everything
                // is freshly placed at the VERY TOP of `forward` (above FastTrack & established).
                for (rawId in appIds) {
                    val app = AppBlockCatalog.appById(rawId) ?: continue
                    val tag = AppBlockCatalog.appCommentTag(device.macAddress, app.id)
                    rules.filter { it.comment.equals(tag, ignoreCase = true) }.forEach { r ->
                        if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                    }
                }
                rules.filter { it.comment.equals(quicTag, ignoreCase = true) }.forEach { r ->
                    if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                }
                val placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(rules.filterNot { it.id in removedIds })

                for (rawId in appIds) {
                    val app = AppBlockCatalog.appById(rawId) ?: continue
                    val tag = AppBlockCatalog.appCommentTag(device.macAddress, app.id)
                    for (domain in app.domains) {
                        client.addTlsAppBlockRule(
                            srcAddress = device.ip,
                            tlsHost = domain,
                            comment = tag,
                            placeBeforeId = placeBeforeId
                        )
                    }
                }
                client.addQuicDropRule(
                    srcAddress = device.ip,
                    comment = quicTag,
                    placeBeforeId = placeBeforeId
                )
                flushConnectionsTwice(client, listOf(device.ip))
            } else {
                val targetTags = appIds.mapNotNull { AppBlockCatalog.appById(it)?.id }
                    .map { AppBlockCatalog.appCommentTag(device.macAddress, it).lowercase() }
                    .toSet()

                rules.filter { targetTags.contains(it.comment.lowercase()) }.forEach { r ->
                    if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                }

                // Check if any OTHER app-block or custom web-block rules still remain for this MAC
                val macPrefix = AppBlockCatalog.appPrefixForMac(device.macAddress)
                val webPrefix = SafeDnsAndWebBlock.webBlockPrefixForMac(device.macAddress)
                val anyRemaining = rules.any { r ->
                    !removedIds.contains(r.id) &&
                        !r.disabled &&
                        (r.comment.startsWith(macPrefix, ignoreCase = true) ||
                            r.comment.startsWith(webPrefix, ignoreCase = true))
                }
                if (!anyRemaining) {
                    rules.filter { it.comment.equals(quicTag, ignoreCase = true) }.forEach { r ->
                        if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                    }
                }
            }
        }
    }

    /** Mutable in-memory view of the router's NAT + filter rules, fetched once and kept in sync locally. */
    class SafeDnsRuleCache(
        val natRules: MutableList<NatRule>,
        val filterRules: MutableList<FirewallRule>
    )

    suspend fun loadSafeDnsRuleCache(client: MikroTikClient): SafeDnsRuleCache =
        SafeDnsRuleCache(
            natRules = runCatching { client.getNatRules() }.getOrDefault(emptyList()).toMutableList(),
            filterRules = client.getFirewallRules().toMutableList()
        )

    suspend fun setDeviceSafeDns(
        settings: RouterSettings,
        device: NetworkDevice,
        enabled: Boolean,
        preferVpn: Boolean = false
    ) {
        if (device.macAddress.isBlank() || device.ip.isBlank()) return
        runWithActiveClient(settings, preferVpn) { resolved ->
            applyDeviceSafeDns(resolved.client, device, enabled, loadSafeDnsRuleCache(resolved.client))
        }
    }

    /** Applies per-device Safe DNS using an already-fetched [cache]; updates the cache with every change. */
    suspend fun applyDeviceSafeDns(
        client: MikroTikClient,
        device: NetworkDevice,
        enabled: Boolean,
        cache: SafeDnsRuleCache
    ) {
        if (device.macAddress.isBlank() || device.ip.isBlank()) return
        val natRules = cache.natRules
        val filterRules = cache.filterRules
        val udpTag = SafeDnsAndWebBlock.safeDnsUdpComment(device.macAddress)
        val tcpTag = SafeDnsAndWebBlock.safeDnsTcpComment(device.macAddress)
        val dotTag = SafeDnsAndWebBlock.safeDnsDotComment(device.macAddress)

        suspend fun removeExisting() {
            val natIds = natRules.filter { SafeDnsAndWebBlock.isSafeDnsCommentForMac(it.comment, device.macAddress) }.map { it.id }
            for (id in natIds) {
                runCatching { client.removeNatRule(id) }
                natRules.removeAll { it.id == id }
            }
            val filterIds = filterRules.filter { it.comment.equals(dotTag, ignoreCase = true) }.map { it.id }
            for (id in filterIds) {
                runCatching { client.removeFirewallFilterRule(id) }
                filterRules.removeAll { it.id == id }
            }
        }

        removeExisting()
        if (enabled) {
            client.addSafeDnsNatRule(
                srcAddress = device.ip,
                protocol = "udp",
                toAddress = SafeDnsAndWebBlock.CLOUDFLARE_FAMILY_DNS,
                comment = udpTag
            )
            client.addSafeDnsNatRule(
                srcAddress = device.ip,
                protocol = "tcp",
                toAddress = SafeDnsAndWebBlock.CLOUDFLARE_FAMILY_DNS,
                comment = tcpTag
            )
            val placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(filterRules)
            client.addDotDropRule(
                srcAddress = device.ip,
                comment = dotTag,
                placeBeforeId = placeBeforeId
            )
            natRules.add(NatRule(id = "local-" + udpTag, chain = "dstnat", action = "dst-nat", srcAddress = device.ip, protocol = "udp", dstPort = "53", toAddresses = SafeDnsAndWebBlock.CLOUDFLARE_FAMILY_DNS, toPorts = "53", comment = udpTag))
            natRules.add(NatRule(id = "local-" + tcpTag, chain = "dstnat", action = "dst-nat", srcAddress = device.ip, protocol = "tcp", dstPort = "53", toAddresses = SafeDnsAndWebBlock.CLOUDFLARE_FAMILY_DNS, toPorts = "53", comment = tcpTag))
            filterRules.add(FirewallRule(id = "local-" + dotTag, chain = "forward", action = "drop", comment = dotTag, srcAddress = device.ip, protocol = "tcp", dstPort = "853"))
        }
    }

    /**
     * v1.9.3 instant Home-Wide +18 Safe DNS: 3 router-wide rules scoped to the LAN subnet.
     * ON : fetch NAT once + filter once, add only the missing home-wide rules (<= 5 API calls).
     * OFF: fetch NAT once + filter once, remove the 3 home-wide rules AND any leftover per-device
     *      mikroguard:safedns: rules from those same lists (upgrade cleanup from v1.9.1/v1.9.2).
     * Returns the resulting home-wide state.
     */
    suspend fun setHomeWideSafeDns(
        settings: RouterSettings,
        enabled: Boolean,
        lanSubnet: String,
        preferVpn: Boolean = false
    ): Boolean {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val cache = loadSafeDnsRuleCache(client)
            val natRules = cache.natRules
            val filterRules = cache.filterRules
            val subnet = lanSubnet.trim().ifBlank { SafeDnsAndWebBlock.FALLBACK_LAN_SUBNET }

            suspend fun removeNat(predicate: (NatRule) -> Boolean) {
                for (id in natRules.filter(predicate).map { it.id }) {
                    runCatching { client.removeNatRule(id) }
                    natRules.removeAll { it.id == id }
                }
            }
            suspend fun removeFilter(predicate: (FirewallRule) -> Boolean) {
                for (id in filterRules.filter(predicate).map { it.id }) {
                    runCatching { client.removeFirewallFilterRule(id) }
                    filterRules.removeAll { it.id == id }
                }
            }

            if (enabled) {
                // Drop disabled leftovers of our own home-wide rules so they don't shadow the new ones.
                removeNat { it.disabled && SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) }
                removeFilter { it.disabled && SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) }

                fun hasNat(tag: String) = natRules.any { !it.disabled && it.comment.trim().equals(tag, ignoreCase = true) }
                if (!hasNat(SafeDnsAndWebBlock.HOMEWIDE_UDP_COMMENT)) {
                    client.addHomeWideSafeDnsNatRule(
                        srcSubnet = subnet,
                        protocol = "udp",
                        toAddress = SafeDnsAndWebBlock.CLOUDFLARE_FAMILY_DNS,
                        comment = SafeDnsAndWebBlock.HOMEWIDE_UDP_COMMENT
                    )
                    natRules.add(NatRule(id = "local-hw-udp", chain = "dstnat", action = "dst-nat", srcAddress = subnet, protocol = "udp", comment = SafeDnsAndWebBlock.HOMEWIDE_UDP_COMMENT))
                }
                if (!hasNat(SafeDnsAndWebBlock.HOMEWIDE_TCP_COMMENT)) {
                    client.addHomeWideSafeDnsNatRule(
                        srcSubnet = subnet,
                        protocol = "tcp",
                        toAddress = SafeDnsAndWebBlock.CLOUDFLARE_FAMILY_DNS,
                        comment = SafeDnsAndWebBlock.HOMEWIDE_TCP_COMMENT
                    )
                    natRules.add(NatRule(id = "local-hw-tcp", chain = "dstnat", action = "dst-nat", srcAddress = subnet, protocol = "tcp", comment = SafeDnsAndWebBlock.HOMEWIDE_TCP_COMMENT))
                }
                if (filterRules.none { !it.disabled && it.comment.trim().equals(SafeDnsAndWebBlock.HOMEWIDE_DOT_COMMENT, ignoreCase = true) }) {
                    client.addDotDropRule(
                        srcAddress = subnet,
                        comment = SafeDnsAndWebBlock.HOMEWIDE_DOT_COMMENT,
                        placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(filterRules)
                    )
                }
                true
            } else {
                removeNat { SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) || SafeDnsAndWebBlock.isPerDeviceSafeDnsComment(it.comment) }
                removeFilter { SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) || SafeDnsAndWebBlock.isPerDeviceSafeDnsComment(it.comment) }
                false
            }
        }
    }

    /** Reads the current router-wide Home-Wide +18 state (2 API calls). */
    suspend fun fetchHomeWideSafeDnsEnabled(settings: RouterSettings, preferVpn: Boolean = false): Boolean {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val cache = loadSafeDnsRuleCache(resolved.client)
            SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(cache.natRules, cache.filterRules)
        }
    }

    suspend fun setDeviceCustomWebsiteBlock(
        settings: RouterSettings,
        device: NetworkDevice,
        rawDomain: String,
        block: Boolean,
        preferVpn: Boolean = false
    ): String? {
        val domain = SafeDnsAndWebBlock.normalizeDomain(rawDomain) ?: return null
        if (device.macAddress.isBlank() || device.ip.isBlank()) return null
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val rules = client.getFirewallRules()
            val tag = SafeDnsAndWebBlock.webBlockComment(device.macAddress, domain)
            val quicTag = AppBlockCatalog.quicCommentTag(device.macAddress)
            val removedIds = HashSet<String>()

            if (block) {
                rules.filter { it.comment.equals(tag, ignoreCase = true) || it.comment.equals(quicTag, ignoreCase = true) }.forEach { r ->
                    if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                }
                val placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(rules.filterNot { it.id in removedIds })
                client.addTlsAppBlockRule(
                    srcAddress = device.ip,
                    tlsHost = SafeDnsAndWebBlock.tlsHostForDomain(domain),
                    comment = tag,
                    placeBeforeId = placeBeforeId
                )
                client.addQuicDropRule(
                    srcAddress = device.ip,
                    comment = quicTag,
                    placeBeforeId = placeBeforeId
                )
                flushConnectionsTwice(client, listOf(device.ip))
            } else {
                rules.filter { it.comment.equals(tag, ignoreCase = true) }.forEach { r ->
                    if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                }
                val macPrefix = AppBlockCatalog.appPrefixForMac(device.macAddress)
                val webPrefix = SafeDnsAndWebBlock.webBlockPrefixForMac(device.macAddress)
                val anyRemaining = rules.any { r ->
                    !removedIds.contains(r.id) &&
                        !r.disabled &&
                        (r.comment.startsWith(macPrefix, ignoreCase = true) ||
                            r.comment.startsWith(webPrefix, ignoreCase = true))
                }
                if (!anyRemaining) {
                    rules.filter { it.comment.equals(quicTag, ignoreCase = true) }.forEach { r ->
                        if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                    }
                }
            }
        }
        return domain
    }

    suspend fun applyCategoryRestrictionsToDevice(
        settings: RouterSettings,
        device: NetworkDevice,
        category: DeviceCategory,
        preferVpn: Boolean = false
    ) {
        applyCategoryRestrictionsToDevices(settings, listOf(device), category, preferVpn)
    }

    /**
     * Applies a category to many devices while fetching the NAT + filter rule lists only ONCE
     * (instead of twice per device for Safe DNS), keeping category Safe DNS toggles snappy.
     */
    suspend fun applyCategoryRestrictionsToDevices(
        settings: RouterSettings,
        devices: List<NetworkDevice>,
        category: DeviceCategory,
        preferVpn: Boolean = false
    ) {
        val targets = devices.filter { it.macAddress.isNotBlank() && it.ip.isNotBlank() }
        if (targets.isEmpty()) return
        var cache: SafeDnsRuleCache? = null
        for (device in targets) {
            if (category.blockedApps.isNotEmpty()) {
                toggleDeviceAppsBlock(settings, device, category.blockedApps.toList(), block = true, preferVpn = preferVpn)
            }
            if (category.safeDnsAdultBlock != device.safeDnsEnabled) {
                runWithActiveClient(settings, preferVpn) { resolved ->
                    val c = cache ?: loadSafeDnsRuleCache(resolved.client).also { cache = it }
                    applyDeviceSafeDns(resolved.client, device, enabled = category.safeDnsAdultBlock, cache = c)
                }
            }
            for (domain in category.customBlockedDomains) {
                if (!device.customBlockedDomains.contains(domain)) {
                    setDeviceCustomWebsiteBlock(settings, device, domain, block = true, preferVpn = preferVpn)
                }
            }
        }
    }

    suspend fun fetchRouterHealth(settings: RouterSettings, preferVpn: Boolean = false): RouterInfo {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val info = resolved.client.getRouterInfo()
            val (tempC, voltage) = runCatching { resolved.client.getRouterHealth() }.getOrDefault(null to "")
            info.copy(
                connectedHost = resolved.host,
                activeRoute = resolved.route,
                temperatureC = tempC,
                voltage = voltage
            )
        }
    }

    suspend fun pingRouterLatencyMs(settings: RouterSettings, preferVpn: Boolean = false): Long {
        val start = System.currentTimeMillis()
        runWithActiveClient(settings, preferVpn) { resolved ->
            resolved.client.getRouterInfo()
        }
        return (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }

    suspend fun rebootRouter(settings: RouterSettings, preferVpn: Boolean = false) {
        runWithActiveClient(settings, preferVpn) { resolved ->
            resolved.client.rebootRouter()
        }
    }

    suspend fun getTrafficFlowStatus(
        settings: RouterSettings,
        preferVpn: Boolean = false,
        collectorHost: String = TrafficFlowStatus.DEFAULT_COLLECTOR_HOST,
        collectorPort: Int = TrafficFlowStatus.DEFAULT_COLLECTOR_PORT
    ): TrafficFlowStatus {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val cfg = resolved.client.getTrafficFlowConfig()
            val targets = resolved.client.getTrafficFlowTargets()
            val rules = runCatching { resolved.client.getFirewallRules() }.getOrDefault(emptyList())
            TrafficFlowPolicy.evaluateStatus(cfg, targets, rules, collectorHost, collectorPort)
        }
    }

    suspend fun configureTrafficFlow(
        settings: RouterSettings,
        enabled: Boolean,
        collectorHost: String = TrafficFlowStatus.DEFAULT_COLLECTOR_HOST,
        collectorPort: Int = TrafficFlowStatus.DEFAULT_COLLECTOR_PORT,
        preferVpn: Boolean = false
    ): TrafficFlowStatus {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val existingTargets = resolved.client.getTrafficFlowTargets()
            val matching = TrafficFlowPolicy.findMatchingTargets(existingTargets, collectorHost, collectorPort)
            if (enabled) {
                resolved.client.setTrafficFlowConfig(
                    enabled = true,
                    interfaces = "all",
                    activeTimeout = "1m",
                    inactiveTimeout = "15s",
                    cacheEntries = "4k"
                )
                if (matching.isEmpty()) {
                    resolved.client.addTrafficFlowTarget(collectorHost, collectorPort, version = "9")
                } else {
                    val primaryId = matching.first()[".id"].orEmpty()
                    if (primaryId.isNotBlank()) {
                        resolved.client.updateTrafficFlowTarget(
                            targetId = primaryId,
                            dstAddress = collectorHost,
                            port = collectorPort,
                            version = "9",
                            disabled = false
                        )
                    }
                    // Deduplicate any extra matching targets
                    matching.drop(1).forEach { extra ->
                        val extraId = extra[".id"].orEmpty()
                        if (extraId.isNotBlank()) {
                            runCatching { resolved.client.removeTrafficFlowTarget(extraId) }
                        }
                    }
                }
            } else {
                resolved.client.setTrafficFlowConfig(enabled = false)
                matching.forEach { target ->
                    val id = target[".id"].orEmpty()
                    if (id.isNotBlank()) {
                        runCatching { resolved.client.removeTrafficFlowTarget(id) }
                    }
                }
            }
            val cfg = resolved.client.getTrafficFlowConfig()
            val targets = resolved.client.getTrafficFlowTargets()
            val rules = runCatching { resolved.client.getFirewallRules() }.getOrDefault(emptyList())
            TrafficFlowPolicy.evaluateStatus(cfg, targets, rules, collectorHost, collectorPort)
        }
    }

    /** v2.0.2: hardware identity + the host actually used, for the stable cloud routerId. */
    suspend fun getRouterHardwareIdentity(
        settings: RouterSettings,
        preferVpn: Boolean = false
    ): Pair<RouterHardwareIdentity, String> {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            val hw = runCatching { resolved.client.getRouterHardwareIdentity() }.getOrDefault(RouterHardwareIdentity())
            hw to resolved.host
        }
    }

    suspend fun fetchDnsCache(
        settings: RouterSettings,
        preferVpn: Boolean = false
    ): List<DnsCacheEntry> {
        return runWithActiveClient(settings, preferVpn) { resolved ->
            resolved.client.getDnsCacheEntries().take(500)
        }
    }
}

object TrafficFlowPolicy {
    fun isTruthy(value: String?): Boolean {
        val v = value.orEmpty().trim().lowercase()
        return v == "true" || v == "yes" || v == "1"
    }

    fun isFastTrackActive(rules: List<FirewallRule>): Boolean =
        rules.any { !it.disabled && it.action.equals("fasttrack-connection", ignoreCase = true) }

    fun findMatchingTargets(
        targets: List<Map<String, String>>,
        collectorHost: String,
        collectorPort: Int
    ): List<Map<String, String>> {
        val hostNorm = collectorHost.trim()
        val portStr = collectorPort.toString()
        return targets.filter { row ->
            val dst = row["dst-address"].orEmpty().trim().substringBefore("/")
            val port = row["port"].orEmpty().trim()
            dst == hostNorm && (port.isBlank() || port == portStr)
        }
    }

    fun evaluateStatus(
        config: Map<String, String>,
        targets: List<Map<String, String>>,
        rules: List<FirewallRule>,
        collectorHost: String = TrafficFlowStatus.DEFAULT_COLLECTOR_HOST,
        collectorPort: Int = TrafficFlowStatus.DEFAULT_COLLECTOR_PORT
    ): TrafficFlowStatus {
        val enabled = isTruthy(config["enabled"])
        val matching = findMatchingTargets(targets, collectorHost, collectorPort)
        val activeTarget = matching.firstOrNull { !isTruthy(it["disabled"]) }
        val version = activeTarget?.get("version").orEmpty().ifBlank { "9" }
        return TrafficFlowStatus(
            enabled = enabled,
            targetHost = collectorHost,
            targetPort = collectorPort,
            version = version,
            targetExists = activeTarget != null,
            fastTrackActive = isFastTrackActive(rules)
        )
    }
}
