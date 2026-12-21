package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import kotlin.random.Random

class DemoMikroTikClient : MikroTikClient {

    private var nextId = 100

    private val leases = mutableListOf(
        DhcpLease("*1", "192.168.88.10", "A4:83:E7:21:4C:11", "Owner-iPhone", "موبايل المنزل", "bound", false, "0s"),
        DhcpLease("*2", "192.168.88.11", "BC:D0:74:8A:91:02", "Work-MBP", "لابتوب الشغل", "bound", false, "0s"),
        DhcpLease("*3", "192.168.88.12", "D8:BB:C1:44:2E:09", "Family-iPhone", "موبايل العائلة", "bound", false, "12s"),
        DhcpLease("*4", "192.168.88.13", "F0:99:B6:32:17:AA", "Kids-iPad", "آيباد الأطفال", "bound", false, "3s"),
        DhcpLease("*5", "192.168.88.14", "7C:2E:BD:55:90:FE", "Samsung-QLED-TV", "تلفزيون الريسبشن", "bound", false, "0s"),
        DhcpLease("*6", "192.168.88.15", "E4:5F:01:6B:33:C0", "PS5-LivingRoom", "بلايستيشن 5", "waiting", false, "2h14m"),
        DhcpLease("*7", "192.168.88.42", "52:54:00:AB:CD:19", "Redmi-Note-13", "", "bound", true, "18s"),
        DhcpLease("*8", "192.168.88.43", "3C:7C:3F:99:10:88", "Guest-Laptop", "", "bound", true, "45s"),
        DhcpLease("*9", "192.168.88.60", "98:FA:9B:04:77:21", "Unknown-Android", "جهاز غير معروف", "bound", false, "5m")
    )

    private val addressLists = mutableListOf(
        AddressListEntry("*A1", "approved_devices", "192.168.88.10", "A4:83:E7:21:4C:11 | موبايل المنزل"),
        AddressListEntry("*A2", "approved_devices", "192.168.88.11", "BC:D0:74:8A:91:02 | لابتوب الشغل"),
        AddressListEntry("*A3", "approved_devices", "192.168.88.12", "D8:BB:C1:44:2E:09 | موبايل العائلة"),
        AddressListEntry("*A4", "approved_devices", "192.168.88.13", "F0:99:B6:32:17:AA | آيباد الأطفال"),
        AddressListEntry("*A5", "approved_devices", "192.168.88.14", "7C:2E:BD:55:90:FE | تلفزيون الريسبشن"),
        AddressListEntry("*A6", "approved_devices", "192.168.88.15", "E4:5F:01:6B:33:C0 | بلايستيشن 5"),
        AddressListEntry("*R1", "rejected_devices", "192.168.88.60", "98:FA:9B:04:77:21 | جهاز غير معروف")
    )

    private val queues = mutableListOf(
        SimpleQueueEntry("*Q1", "dev-192.168.88.10", "192.168.88.10", 412_000_000L, 2_850_000_000L, 420_000L, 3_600_000L, "0/0", "موبايل المنزل"),
        SimpleQueueEntry("*Q2", "dev-192.168.88.11", "192.168.88.11", 1_920_000_000L, 8_420_000_000L, 1_850_000L, 12_400_000L, "0/0", "لابتوب الشغل"),
        SimpleQueueEntry("*Q3", "dev-192.168.88.12", "192.168.88.12", 290_000_000L, 1_740_000_000L, 120_000L, 1_250_000L, "0/0", "موبايل العائلة"),
        SimpleQueueEntry("*Q4", "dev-192.168.88.13", "192.168.88.13", 145_000_000L, 4_120_000_000L, 210_000L, 4_800_000L, "10M/10M", "آيباد الأطفال"),
        SimpleQueueEntry("*Q5", "dev-192.168.88.14", "192.168.88.14", 310_000_000L, 14_600_000_000L, 350_000L, 16_200_000L, "20M/20M", "تلفزيون الريسبشن"),
        SimpleQueueEntry("*Q6", "dev-192.168.88.15", "192.168.88.15", 890_000_000L, 22_300_000_000L, 0L, 0L, "0/0", "بلايستيشن 5")
    )

    private val firewallRules = mutableListOf(
        FirewallRule("*F1", "forward", "accept", "established,related", false),
        FirewallRule("*F2", "forward", "drop", "MIKROTEK_REJECTED_DROP", false),
        FirewallRule("*F3", "forward", "accept", "MIKROTEK_APPROVED_ACCEPT", false),
        FirewallRule("*F4", "forward", "drop", "MIKROTEK_DEFAULT_BLOCK", false)
    )

    override suspend fun getRouterInfo(): RouterInfo {
        return RouterInfo(
            identity = "Home-Router-hEX",
            boardName = "RB750Gr3 (Demo)",
            version = "7.16.2 (stable)",
            cpuLoad = Random.nextInt(4, 16),
            uptime = "12d 06:41:22",
            freeMemoryBytes = 198_000_000L,
            totalMemoryBytes = 268_435_456L,
            connectedHost = "192.168.88.1",
            activeRoute = ActiveRoute.DEMO
        )
    }

    override suspend fun getDhcpLeases(): List<DhcpLease> = leases.toList()

    override suspend fun getAddressLists(): List<AddressListEntry> = addressLists.toList()

    override suspend fun getSimpleQueues(): List<SimpleQueueEntry> {
        for (i in queues.indices) {
            val q = queues[i]
            if (q.downloadRateBps > 0 || q.uploadRateBps > 0) {
                val dlDelta = Random.nextLong(-400_000L, 600_000L)
                val ulDelta = Random.nextLong(-80_000L, 120_000L)
                val newDlRate = (q.downloadRateBps + dlDelta).coerceIn(50_000L, 25_000_000L)
                val newUlRate = (q.uploadRateBps + ulDelta).coerceIn(10_000L, 5_000_000L)
                queues[i] = q.copy(
                    downloadRateBps = newDlRate,
                    uploadRateBps = newUlRate,
                    downloadBytes = q.downloadBytes + (newDlRate / 8L),
                    uploadBytes = q.uploadBytes + (newUlRate / 8L)
                )
            }
        }
        return queues.toList()
    }

    override suspend fun getFirewallRules(): List<FirewallRule> = firewallRules.toList()

    override suspend fun getNeighbors(): List<NeighborEntry> = listOf(
        NeighborEntry(
            macAddress = "3C:7C:3F:99:10:88",
            address = "192.168.88.43",
            identity = "ASUS-Workstation",
            platform = "Linux",
            board = "x86_64"
        )
    )

    override suspend fun makeLeaseStatic(leaseId: String) {
        val idx = leases.indexOfFirst { it.id == leaseId }
        if (idx >= 0) leases[idx] = leases[idx].copy(dynamic = false)
    }

    override suspend fun updateLeaseComment(leaseId: String, comment: String) {
        val idx = leases.indexOfFirst { it.id == leaseId }
        if (idx >= 0) leases[idx] = leases[idx].copy(comment = comment)
    }

    override suspend fun addAddressListEntry(list: String, address: String, comment: String) {
        val newId = "*" + (nextId++)
        addressLists.add(AddressListEntry(newId, list, address, comment))
    }

    override suspend fun removeAddressListEntry(entryId: String) {
        addressLists.removeAll { it.id == entryId }
    }

    override suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String) {
        val ip = target.substringBefore("/")
        val newId = "*" + (nextId++)
        queues.add(SimpleQueueEntry(newId, name, ip, 0L, 0L, 64_000L, 450_000L, maxLimit, comment))
    }

    override suspend fun updateSimpleQueue(queueId: String, maxLimit: String?, comment: String?) {
        val idx = queues.indexOfFirst { it.id == queueId }
        if (idx >= 0) {
            val cur = queues[idx]
            queues[idx] = cur.copy(
                maxLimit = maxLimit ?: cur.maxLimit,
                comment = comment ?: cur.comment
            )
        }
    }

    override suspend fun resetSimpleQueueCounters(queueId: String) {
        val idx = queues.indexOfFirst { it.id == queueId }
        if (idx >= 0) {
            queues[idx] = queues[idx].copy(downloadBytes = 0L, uploadBytes = 0L)
        }
    }

    override suspend fun addAddressListEntryWithTimeout(list: String, address: String, comment: String, timeout: String) {
        val newId = "*" + (nextId++)
        addressLists.add(AddressListEntry(newId, list, address, comment, false, timeout))
    }

    override suspend fun addFirewallFilterRule(chain: String, action: String, srcMacAddress: String, time: String, comment: String) {
        val newId = "*" + (nextId++)
        firewallRules.add(FirewallRule(newId, chain, action, comment, false, srcMacAddress, time))
    }

    override suspend fun removeFirewallFilterRule(ruleId: String) {
        firewallRules.removeAll { it.id == ruleId }
    }

    override suspend fun addTlsAppBlockRule(srcAddress: String, tlsHost: String, comment: String, placeBeforeId: String?) {
        val newId = "*" + (nextId++)
        val rule = FirewallRule(
            id = newId,
            chain = "forward",
            action = "drop",
            comment = comment,
            disabled = false,
            srcAddress = srcAddress,
            protocol = "tcp",
            dstPort = "443",
            tlsHost = tlsHost
        )
        val idx = if (!placeBeforeId.isNullOrBlank()) firewallRules.indexOfFirst { it.id == placeBeforeId } else -1
        if (idx >= 0) firewallRules.add(idx, rule) else firewallRules.add(rule)
    }

    override suspend fun addQuicDropRule(srcAddress: String, comment: String, placeBeforeId: String?) {
        val newId = "*" + (nextId++)
        val rule = FirewallRule(
            id = newId,
            chain = "forward",
            action = "drop",
            comment = comment,
            disabled = false,
            srcAddress = srcAddress,
            protocol = "udp",
            dstPort = "443"
        )
        val idx = if (!placeBeforeId.isNullOrBlank()) firewallRules.indexOfFirst { it.id == placeBeforeId } else -1
        if (idx >= 0) firewallRules.add(idx, rule) else firewallRules.add(rule)
    }

    private val natRules = mutableListOf<NatRule>()
    private val demoScripts = mutableMapOf<String, String>()
    private val demoSchedulers = mutableSetOf<String>()

    override suspend fun getSystemScriptSource(name: String): String? = demoScripts[name]

    override suspend fun upsertSystemScript(name: String, source: String, comment: String) {
        demoScripts[name] = source
    }

    override suspend fun hasSystemScheduler(name: String): Boolean = demoSchedulers.contains(name)

    override suspend fun ensureSystemScheduler(name: String, interval: String, onEvent: String, comment: String) {
        demoSchedulers.add(name)
    }

    override suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean) {
        val idx = firewallRules.indexOfFirst { it.id == ruleId }
        if (idx >= 0) {
            firewallRules[idx] = firewallRules[idx].copy(disabled = disabled)
        }
    }

    override suspend fun getNatRules(): List<NatRule> = natRules.toList()

    override suspend fun addSafeDnsNatRule(srcAddress: String, protocol: String, toAddress: String, comment: String) {
        natRules.add(
            NatRule(
                id = "*" + (nextId++),
                chain = "dstnat",
                action = "dst-nat",
                srcAddress = srcAddress,
                protocol = protocol,
                dstPort = "53",
                toAddresses = toAddress,
                toPorts = "53",
                comment = comment,
                disabled = false
            )
        )
    }

    override suspend fun removeNatRule(ruleId: String) {
        natRules.removeAll { it.id == ruleId }
    }

    override suspend fun addDotDropRule(srcAddress: String, comment: String, placeBeforeId: String?) {
        val rule = FirewallRule(
            id = "*" + (nextId++),
            chain = "forward",
            action = "drop",
            comment = comment,
            disabled = false,
            srcAddress = srcAddress,
            protocol = "tcp",
            dstPort = "853"
        )
        val idx = if (!placeBeforeId.isNullOrBlank()) firewallRules.indexOfFirst { it.id == placeBeforeId } else -1
        if (idx >= 0) firewallRules.add(idx, rule) else firewallRules.add(rule)
    }

    override suspend fun getRouterHealth(): Pair<Int?, String> = 44 to "24.1V"

    override suspend fun rebootRouter() { /* demo no-op */ }
}
