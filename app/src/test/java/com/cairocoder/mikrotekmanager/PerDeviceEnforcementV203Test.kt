package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.DeviceAggregator
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.network.MikroTikClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerDeviceEnforcementV203Test {

    private class RecordingFirewallClient : MikroTikClient {
        val addressLists = mutableListOf<AddressListEntry>()
        val filterRules = mutableListOf(
            FirewallRule("*0", "input", "accept", "defconf: accept established", false, connectionState = "established,related"),
            FirewallRule("*1", "forward", "fasttrack-connection", "defconf: fasttrack", false, connectionState = "established,related"),
            FirewallRule("*2", "forward", "accept", "defconf: accept established,related", false, connectionState = "established,related"),
            FirewallRule("*3", "forward", "drop", "defconf: drop invalid", false, connectionState = "invalid")
        )
        val rawRules = mutableListOf<FirewallRule>()
        val flushedIps = mutableListOf<String>()
        val trafficFlowTargetPayloads = mutableListOf<Map<String, String>>()
        private var nextId = 100

        override suspend fun getRouterInfo() = RouterInfo(identity = "hEX", version = "7.15", boardName = "RB750Gr3")
        override suspend fun getDhcpLeases(): List<DhcpLease> = emptyList()
        override suspend fun getAddressLists(): List<AddressListEntry> = addressLists.toList()
        override suspend fun getSimpleQueues(): List<SimpleQueueEntry> = emptyList()
        override suspend fun getFirewallRules(): List<FirewallRule> = filterRules.toList()
        override suspend fun getFirewallRawRules(): List<FirewallRule> = rawRules.toList()

        override suspend fun makeLeaseStatic(leaseId: String) {}
        override suspend fun updateLeaseComment(leaseId: String, comment: String) {}
        override suspend fun addAddressListEntry(list: String, address: String, comment: String) {
            addressLists.add(AddressListEntry("*${nextId++}", list, address, comment, false))
        }
        override suspend fun addAddressListEntryWithTimeout(list: String, address: String, comment: String, timeout: String) {
            addressLists.add(AddressListEntry("*${nextId++}", list, address, comment, false, timeout))
        }
        override suspend fun removeAddressListEntry(entryId: String) {
            addressLists.removeAll { it.id == entryId }
        }
        override suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String) {}
        override suspend fun updateSimpleQueue(queueId: String, maxLimit: String?, comment: String?) {}
        override suspend fun resetSimpleQueueCounters(queueId: String) {}
        override suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean) {}

        override suspend fun removeFirewallFilterRule(ruleId: String) {
            filterRules.removeAll { it.id == ruleId }
        }

        override suspend fun addFirewallRawDropAddressListRule(
            chain: String,
            listField: String,
            listName: String,
            comment: String,
            placeBeforeId: String?
        ) {
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = chain,
                action = "drop",
                comment = comment,
                disabled = false,
                srcAddressList = if (listField == "src-address-list") listName else ""
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) rawRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) rawRules.add(idx, rule) else rawRules.add(rule)
        }

        override suspend fun addFirewallFilterDropAddressListRule(
            listField: String,
            listName: String,
            comment: String,
            placeBeforeId: String?
        ) {
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = "forward",
                action = "drop",
                comment = comment,
                disabled = false,
                srcAddressList = if (listField == "src-address-list") listName else ""
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) filterRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) filterRules.add(idx, rule) else filterRules.add(rule)
        }

        override suspend fun addTlsAppBlockRule(
            srcAddress: String,
            tlsHost: String,
            comment: String,
            placeBeforeId: String?
        ) {
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = "forward",
                action = "drop",
                comment = comment,
                disabled = false,
                srcAddress = srcAddress,
                protocol = "tcp",
                dstPort = "443",
                tlsHost = tlsHost
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) filterRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) filterRules.add(idx, rule) else filterRules.add(rule)
        }

        override suspend fun addQuicDropRule(srcAddress: String, comment: String, placeBeforeId: String?) {
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = "forward",
                action = "drop",
                comment = comment,
                disabled = false,
                srcAddress = srcAddress,
                protocol = "udp",
                dstPort = "443"
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) filterRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) filterRules.add(idx, rule) else filterRules.add(rule)
        }

        override suspend fun removeFirewallConnectionsForIp(ip: String): Int {
            flushedIps.add(ip)
            return 3
        }

        override suspend fun addTrafficFlowTarget(dstAddress: String, port: Int, version: String) {
            trafficFlowTargetPayloads.add(
                mapOf(
                    "dst-address" to dstAddress,
                    "port" to port.toString(),
                    "version" to version,
                    "disabled" to "no"
                )
            )
        }
    }

    private val settings = RouterSettings(localHost = "192.168.88.1", username = "admin", password = "test", demoMode = false)
    private val sampleDevice = NetworkDevice(
        ip = "192.168.88.246",
        macAddress = "46:E1:CE:A5:25:1F",
        hostName = "iPhone",
        nickname = "iPhone 13 Pro",
        status = DeviceStatus.APPROVED,
        isOnline = true,
        lastSeen = "now",
        isStaticLease = true,
        leaseId = "*L1",
        approvedListId = "*A1",
        rejectedListId = null,
        queueId = null,
        downloadBytes = 0L,
        uploadBytes = 0L,
        downloadRateBps = 0L,
        uploadRateBps = 0L,
        maxLimit = "0/0"
    )

    @Test
    fun blockDeviceInstallsRawPreroutingAndTopFilterDropsAndFlushesConnections() = runTest {
        val client = RecordingFirewallClient()
        val repo = MikroTikRepository(clientFactory = { _, _, _ -> client })

        repo.rejectDevice(settings, sampleDevice)

        // 1. Added to rejected_devices
        assertTrue(client.addressLists.any { it.list == DeviceAggregator.LIST_REJECTED && it.address == sampleDevice.ip })
        // 2. Both raw prerouting src & dst drop rules installed
        assertTrue(client.rawRules.any { it.chain == "prerouting" && it.action == "drop" && it.comment == MikroTikRepository.RAW_REJECTED_SRC_COMMENT })
        assertTrue(client.rawRules.any { it.chain == "prerouting" && it.action == "drop" && it.comment == MikroTikRepository.RAW_REJECTED_DST_COMMENT })
        // 3. Filter forward drop rule placed BEFORE fasttrack-connection (*1)
        val forward = client.filterRules.filter { it.chain == "forward" }
        val dropIdx = forward.indexOfFirst { it.comment == MikroTikRepository.FILTER_REJECTED_SRC_COMMENT }
        val ftIdx = forward.indexOfFirst { it.id == "*1" }
        assertTrue("Expected filter drop before fasttrack (dropIdx=$dropIdx, ftIdx=$ftIdx)", dropIdx in 0 until ftIdx)
        // 4. Active connections flushed
        assertTrue(client.flushedIps.isNotEmpty() && client.flushedIps.all { it == "192.168.88.246" })

        // Idempotent: second block does not duplicate raw/filter rules
        repo.rejectDevice(settings, sampleDevice.copy(ip = "192.168.88.249"))
        assertEquals(2, client.rawRules.size)
        assertEquals(1, client.filterRules.count { it.comment == MikroTikRepository.FILTER_REJECTED_SRC_COMMENT })
    }

    @Test
    fun pauseDeviceEnforcesRawPreroutingDropsAndFlushesConnections() = runTest {
        val client = RecordingFirewallClient()
        val repo = MikroTikRepository(clientFactory = { _, _, _ -> client })

        repo.pauseDevice(settings, sampleDevice, "1h")

        assertTrue(client.addressLists.any { it.list == DeviceAggregator.LIST_REJECTED && it.address == sampleDevice.ip && it.timeout == "1h" })
        assertEquals(2, client.rawRules.size)
        assertTrue(client.flushedIps.isNotEmpty() && client.flushedIps.all { it == "192.168.88.246" })
    }

    @Test
    fun appBlockPlacesYoutubeAndQuicRulesAboveFasttrackAndFlushesConnections() = runTest {
        val client = RecordingFirewallClient()
        val repo = MikroTikRepository(clientFactory = { _, _, _ -> client })

        repo.toggleDeviceAppBlock(settings, sampleDevice, "youtube", block = true)

        val forward = client.filterRules.filter { it.chain == "forward" }
        val fasttrackIdx = forward.indexOfFirst { it.id == "*1" }
        val ytTag = AppBlockCatalog.appCommentTag(sampleDevice.macAddress, "youtube")
        val quicTag = AppBlockCatalog.quicCommentTag(sampleDevice.macAddress)

        val ytRules = forward.filter { it.comment == ytTag }
        assertTrue("Expected YouTube tls-host rules including youtubei.googleapis.com", ytRules.any { it.tlsHost == "*youtubei.googleapis.com" })
        assertTrue("All YouTube rules must sit BEFORE fasttrack", ytRules.all { forward.indexOf(it) < fasttrackIdx })

        val quicIdx = forward.indexOfFirst { it.comment == quicTag }
        assertTrue("QUIC UDP 443 drop must sit BEFORE fasttrack", quicIdx in 0 until fasttrackIdx)
        assertTrue(client.flushedIps.isNotEmpty() && client.flushedIps.all { it == "192.168.88.246" })
    }

    @Test
    fun facebookCatalogCoversFbComAndFacebookNet() {
        val fb = AppBlockCatalog.appById("facebook")!!
        assertTrue(fb.domains.contains("*facebook.com"))
        assertTrue(fb.domains.contains("*fb.com"))
        assertTrue(fb.domains.contains("*fbcdn.net"))
        assertTrue(fb.domains.contains("*facebook.net"))
    }

    @Test
    fun trafficFlowTargetUsesDisabledNotEnabled() = runTest {
        val client = RecordingFirewallClient()
        val repo = MikroTikRepository(clientFactory = { _, _, _ -> client })
        repo.configureTrafficFlow(settings, enabled = true, collectorHost = "91.229.245.170", collectorPort = 2055)
        assertEquals(1, client.trafficFlowTargetPayloads.size)
        val p = client.trafficFlowTargetPayloads.first()
        assertFalse("Must NOT send invalid 'enabled' param on traffic-flow target", p.containsKey("enabled"))
        assertEquals("no", p["disabled"])
    }
}
