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
        const val USAGE_COLLECTOR_SCHEDULER = "mikrotek_usage_collector"
        const val USAGE_DB_SCRIPT = "mikrotek_usage_db"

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
            val placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(rules)
            val quicTag = AppBlockCatalog.quicCommentTag(device.macAddress)
            val removedIds = HashSet<String>()

            if (block) {
                for (rawId in appIds) {
                    val app = AppBlockCatalog.appById(rawId) ?: continue
                    val tag = AppBlockCatalog.appCommentTag(device.macAddress, app.id)
                    // Clean up any stale rules for this exact app tag first
                    rules.filter { it.comment.equals(tag, ignoreCase = true) }.forEach { r ->
                        if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                    }
                    for (domain in app.domains) {
                        client.addTlsAppBlockRule(
                            srcAddress = device.ip,
                            tlsHost = domain,
                            comment = tag,
                            placeBeforeId = placeBeforeId
                        )
                    }
                }
                val hasQuic = rules.any { !it.disabled && it.comment.equals(quicTag, ignoreCase = true) }
                if (!hasQuic) {
                    client.addQuicDropRule(
                        srcAddress = device.ip,
                        comment = quicTag,
                        placeBeforeId = placeBeforeId
                    )
                }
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

    suspend fun setDeviceSafeDns(
        settings: RouterSettings,
        device: NetworkDevice,
        enabled: Boolean,
        preferVpn: Boolean = false
    ) {
        if (device.macAddress.isBlank() || device.ip.isBlank()) return
        runWithActiveClient(settings, preferVpn) { resolved ->
            val client = resolved.client
            val natRules = runCatching { client.getNatRules() }.getOrDefault(emptyList())
            val filterRules = client.getFirewallRules()
            val udpTag = SafeDnsAndWebBlock.safeDnsUdpComment(device.macAddress)
            val tcpTag = SafeDnsAndWebBlock.safeDnsTcpComment(device.macAddress)
            val dotTag = SafeDnsAndWebBlock.safeDnsDotComment(device.macAddress)

            if (enabled) {
                natRules.filter { SafeDnsAndWebBlock.isSafeDnsCommentForMac(it.comment, device.macAddress) }
                    .forEach { runCatching { client.removeNatRule(it.id) } }
                filterRules.filter { it.comment.equals(dotTag, ignoreCase = true) }
                    .forEach { runCatching { client.removeFirewallFilterRule(it.id) } }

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
            } else {
                natRules.filter { SafeDnsAndWebBlock.isSafeDnsCommentForMac(it.comment, device.macAddress) }
                    .forEach { runCatching { client.removeNatRule(it.id) } }
                filterRules.filter { it.comment.equals(dotTag, ignoreCase = true) }
                    .forEach { runCatching { client.removeFirewallFilterRule(it.id) } }
            }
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
            val placeBeforeId = AppBlockCatalog.findPlaceBeforeRuleId(rules)
            val tag = SafeDnsAndWebBlock.webBlockComment(device.macAddress, domain)
            val quicTag = AppBlockCatalog.quicCommentTag(device.macAddress)
            val removedIds = HashSet<String>()

            if (block) {
                rules.filter { it.comment.equals(tag, ignoreCase = true) }.forEach { r ->
                    if (removedIds.add(r.id)) runCatching { client.removeFirewallFilterRule(r.id) }
                }
                client.addTlsAppBlockRule(
                    srcAddress = device.ip,
                    tlsHost = SafeDnsAndWebBlock.tlsHostForDomain(domain),
                    comment = tag,
                    placeBeforeId = placeBeforeId
                )
                val hasQuic = rules.any { !it.disabled && it.comment.equals(quicTag, ignoreCase = true) }
                if (!hasQuic) {
                    client.addQuicDropRule(
                        srcAddress = device.ip,
                        comment = quicTag,
                        placeBeforeId = placeBeforeId
                    )
                }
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
        if (device.macAddress.isBlank() || device.ip.isBlank()) return
        if (category.blockedApps.isNotEmpty()) {
            toggleDeviceAppsBlock(settings, device, category.blockedApps.toList(), block = true, preferVpn = preferVpn)
        }
        if (category.safeDnsAdultBlock != device.safeDnsEnabled) {
            setDeviceSafeDns(settings, device, enabled = category.safeDnsAdultBlock, preferVpn = preferVpn)
        }
        for (domain in category.customBlockedDomains) {
            if (!device.customBlockedDomains.contains(domain)) {
                setDeviceCustomWebsiteBlock(settings, device, domain, block = true, preferVpn = preferVpn)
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
}
