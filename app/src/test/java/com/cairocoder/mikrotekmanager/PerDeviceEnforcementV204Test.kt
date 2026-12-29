package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.DeviceAggregator
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.RouterConnectionUiPolicy
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterApiBadgeStatus
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.network.MikroTikClient
import com.cairocoder.mikrotekmanager.network.RouterOsRestClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerDeviceEnforcementV204Test {

    private class RecordingV204Client : MikroTikClient {
        val leases = mutableListOf(
            DhcpLease(id = "*L1", address = "192.168.88.55", macAddress = "AA:BB:CC:DD:EE:01", hostName = "iPhone-17-Pro-Max", status = "bound")
        )
        val addressLists = mutableListOf<AddressListEntry>()
        // Rule *D0 is the exact MikroTik RouterOS dynamic FastTrack dummy rule at index 0 of forward!
        val filterRules = mutableListOf(
            FirewallRule("*I0", "input", "accept", "defconf: accept established", false, connectionState = "established,related"),
            FirewallRule("*D0", "forward", "passthrough", "special dummy rule to show fasttrack counters", false, dynamic = true),
            FirewallRule("*F1", "forward", "fasttrack-connection", "defconf: fasttrack", false, connectionState = "established,related"),
            FirewallRule("*F2", "forward", "accept", "defconf: accept established,related", false, connectionState = "established,related")
        )
        val rawRules = mutableListOf<FirewallRule>()
        val ipv6RawRules = mutableListOf<FirewallRule>()
        val leaseBlockAccessHistory = mutableListOf<Pair<String, Boolean>>()
        val rawPlaceBeforeArgs = mutableListOf<String?>()
        val filterPlaceBeforeArgs = mutableListOf<String?>()
        val flushedIps = mutableListOf<String>()
        private var nextId = 500

        override suspend fun getRouterInfo() = RouterInfo(identity = "MikroTik", boardName = "RB750Gr3", version = "7.16", cpuLoad = 5, uptime = "1d")
        override suspend fun getDhcpLeases(): List<DhcpLease> = leases.toList()
        override suspend fun getAddressLists(): List<AddressListEntry> = addressLists.toList()
        override suspend fun getSimpleQueues(): List<SimpleQueueEntry> = emptyList()
        override suspend fun getFirewallRules(): List<FirewallRule> = filterRules.toList()
        override suspend fun makeLeaseStatic(leaseId: String) {}
        override suspend fun updateLeaseComment(leaseId: String, comment: String) {}
        override suspend fun setLeaseBlockAccess(leaseId: String, blockAccess: Boolean) {
            leaseBlockAccessHistory.add(leaseId to blockAccess)
        }
        override suspend fun addAddressListEntry(list: String, address: String, comment: String) {
            if (addressLists.any { it.list == list && it.address == address }) {
                throw IllegalStateException("failure: already have such entry")
            }
            addressLists.add(AddressListEntry("*${nextId++}", list, address, comment, false))
        }
        override suspend fun addAddressListEntryWithTimeout(list: String, address: String, comment: String, timeout: String) {
            if (addressLists.any { it.list == list && it.address == address }) {
                throw IllegalStateException("failure: already have such entry")
            }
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
        override suspend fun getFirewallRawRules(): List<FirewallRule> = rawRules.toList()
        override suspend fun removeFirewallRawRule(ruleId: String) {
            rawRules.removeAll { it.id == ruleId }
        }
        override suspend fun addFirewallRawDropAddressListRule(
            chain: String,
            listField: String,
            listName: String,
            comment: String,
            placeBeforeId: String?
        ) {
            rawPlaceBeforeArgs.add(placeBeforeId)
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = chain,
                action = "drop",
                comment = comment,
                srcAddressList = if (listField == "src-address-list") listName else "",
                dstAddressList = if (listField == "dst-address-list") listName else ""
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) rawRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) rawRules.add(idx, rule) else rawRules.add(rule)
        }
        override suspend fun addFirewallRawDropMacRule(
            chain: String,
            srcMacAddress: String,
            comment: String,
            placeBeforeId: String?
        ) {
            rawPlaceBeforeArgs.add(placeBeforeId)
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = chain,
                action = "drop",
                comment = comment,
                srcMacAddress = srcMacAddress.uppercase()
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) rawRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) rawRules.add(idx, rule) else rawRules.add(rule)
        }
        override suspend fun getIpv6FirewallRawRules(): List<FirewallRule> = ipv6RawRules.toList()
        override suspend fun addIpv6FirewallRawDropMacRule(
            chain: String,
            srcMacAddress: String,
            comment: String,
            placeBeforeId: String?
        ) {
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = chain,
                action = "drop",
                comment = comment,
                srcMacAddress = srcMacAddress.uppercase()
            )
            ipv6RawRules.add(rule)
        }
        override suspend fun removeIpv6FirewallRawRule(ruleId: String) {
            ipv6RawRules.removeAll { it.id == ruleId }
        }
        override suspend fun addFirewallFilterDropAddressListRule(
            listField: String,
            listName: String,
            comment: String,
            placeBeforeId: String?
        ) {
            filterPlaceBeforeArgs.add(placeBeforeId)
            val rule = FirewallRule(
                id = "*${nextId++}",
                chain = "forward",
                action = "drop",
                comment = comment,
                srcAddressList = if (listField == "src-address-list") listName else "",
                dstAddressList = if (listField == "dst-address-list") listName else ""
            )
            val idx = if (!placeBeforeId.isNullOrBlank()) filterRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) filterRules.add(idx, rule) else filterRules.add(rule)
        }
        override suspend fun removeFirewallConnectionsForIp(ip: String): Int {
            flushedIps.add(ip)
            return 3
        }
        override suspend fun addTlsAppBlockRule(srcAddress: String, tlsHost: String, comment: String, placeBeforeId: String?) {
            filterPlaceBeforeArgs.add(placeBeforeId)
            val rule = FirewallRule("*${nextId++}", "forward", "drop", comment, false, srcAddress = srcAddress, protocol = "tcp", dstPort = "443", tlsHost = tlsHost)
            val idx = if (!placeBeforeId.isNullOrBlank()) filterRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) filterRules.add(idx, rule) else filterRules.add(rule)
        }
        override suspend fun addQuicDropRule(srcAddress: String, comment: String, placeBeforeId: String?) {
            filterPlaceBeforeArgs.add(placeBeforeId)
            val rule = FirewallRule("*${nextId++}", "forward", "drop", comment, false, srcAddress = srcAddress, protocol = "udp", dstPort = "443")
            val idx = if (!placeBeforeId.isNullOrBlank()) filterRules.indexOfFirst { it.id == placeBeforeId } else -1
            if (idx >= 0) filterRules.add(idx, rule) else filterRules.add(rule)
        }
    }

    private val settings = RouterSettings(localHost = "192.168.88.1", username = "admin", password = "pw")
    private val iphone = NetworkDevice(
        ip = "192.168.88.55",
        macAddress = "AA:BB:CC:DD:EE:01",
        hostName = "iPhone-17-Pro-Max",
        nickname = "iPhone 17 Pro Max",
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
    fun findPlaceBeforeSkipsDynamicFastTrackDummyRule() {
        val rules = listOf(
            FirewallRule("*0", "forward", "passthrough", "special dummy rule to show fasttrack counters", false, dynamic = true),
            FirewallRule("*1", "forward", "fasttrack-connection", "defconf: fasttrack", false)
        )
        assertEquals("*1", AppBlockCatalog.findPlaceBeforeRuleId(rules))
        assertNull(AppBlockCatalog.findFirstRawPreroutingRuleId(emptyList()))
    }

    @Test
    fun rejectDeviceEnforcesRawFilterMacIpv6LeaseBlockAndDoubleFlush() = runTest {
        val client = RecordingV204Client()
        val repo = MikroTikRepository { _, _, _ -> client }

        repo.rejectDevice(settings, iphone)

        // Raw table started empty -> first raw rule must NOT receive a bogus place-before ID
        assertNull(client.rawPlaceBeforeArgs.first())
        // Filter rules MUST target *F1 (skipping dynamic *D0)
        assertTrue(client.filterPlaceBeforeArgs.all { it == "*F1" })
        // Both IPv4 raw address-list drops + per-device MAC drop present
        assertTrue(client.rawRules.any { it.comment == MikroTikRepository.RAW_REJECTED_SRC_COMMENT })
        assertTrue(client.rawRules.any { it.comment == MikroTikRepository.RAW_REJECTED_DST_COMMENT })
        assertTrue(client.rawRules.any { it.srcMacAddress == "AA:BB:CC:DD:EE:01" })
        // IPv6 MAC raw drop present
        assertTrue(client.ipv6RawRules.any { it.srcMacAddress == "AA:BB:CC:DD:EE:01" })
        // DHCP lease block-access=yes set
        assertEquals(listOf("*L1" to true), client.leaseBlockAccessHistory)
        // Double sweep connection flush executed
        assertEquals(2, client.flushedIps.count { it == "192.168.88.55" })

        // Unblock (approveDevice) must cleanly undo MAC rules and lease block-access
        repo.approveDevice(settings, iphone.copy(status = DeviceStatus.BLOCKED))
        assertFalse(client.rawRules.any { it.srcMacAddress == "AA:BB:CC:DD:EE:01" })
        assertFalse(client.ipv6RawRules.any { it.srcMacAddress == "AA:BB:CC:DD:EE:01" })
        assertEquals("*L1" to false, client.leaseBlockAccessHistory.last())
    }

    @Test
    fun pauseDeviceDeduplicatesStaleEntryEnforcesRulesAndDoubleFlushes() = runTest {
        val client = RecordingV204Client()
        // Pre-populate a stale rejected_devices entry even though device.rejectedListId is null
        client.addressLists.add(AddressListEntry("*OLD", DeviceAggregator.LIST_REJECTED, "192.168.88.55", "old", false))
        val repo = MikroTikRepository { _, _, _ -> client }

        repo.pauseDevice(settings, iphone, "1h")

        val entries = client.addressLists.filter { it.list == DeviceAggregator.LIST_REJECTED && it.address == "192.168.88.55" }
        assertEquals(1, entries.size)
        assertEquals("1h", entries.first().timeout)
        assertTrue(client.rawRules.any { it.comment == MikroTikRepository.RAW_REJECTED_SRC_COMMENT })
        assertTrue(client.rawRules.any { it.comment == MikroTikRepository.RAW_REJECTED_DST_COMMENT })
        assertTrue(client.filterPlaceBeforeArgs.all { it == "*F1" })
        assertEquals(2, client.flushedIps.count { it == "192.168.88.55" })
    }

    @Test
    fun extractMatchingConnectionIdsHandlesAllFourFieldsAndAvoidsPrefixCollision() {
        val json = """
            [
              {".id":"*1","src-address":"192.168.88.15:54321","dst-address":"142.250.1.1:443"},
              {".id":"*2","src-address":"142.250.1.1:443","dst-address":"192.168.88.15:54322"},
              {".id":"*3","src-address":"10.0.0.1:80","reply-src-address":"192.168.88.15:8080"},
              {".id":"*4","src-address":"10.0.0.2:80","reply-dst-address":"192.168.88.15"},
              {".id":"*5","src-address":"192.168.88.150:443","dst-address":"8.8.8.8:443"},
              {".id":"*6","src-address":"[2001:db8::1]:443","dst-address":"[2001:db8::2]:443"}
            ]
        """.trimIndent()
        assertEquals(listOf("*1", "*2", "*3", "*4"), RouterOsRestClient.extractMatchingConnectionIds(json, "192.168.88.15"))
        assertEquals(listOf("*6"), RouterOsRestClient.extractMatchingConnectionIds(json, "2001:db8::1"))
    }

    @Test
    fun routerConnectionPolicyMatchesHeaderReadyState() {
        // Header says Router Ready even when routerInfo hasn't been fetched yet
        assertTrue(RouterConnectionUiPolicy.isConnected(RouterApiBadgeStatus.READY, ActiveRoute.LOCAL, null))
        assertFalse(RouterConnectionUiPolicy.shouldStartExpanded(RouterApiBadgeStatus.READY, ActiveRoute.LOCAL, null))

        // WireGuard route active -> Connected & collapsed
        assertTrue(RouterConnectionUiPolicy.isConnected(RouterApiBadgeStatus.SYNCING, ActiveRoute.WIREGUARD, null))
        assertFalse(RouterConnectionUiPolicy.shouldStartExpanded(RouterApiBadgeStatus.SYNCING, ActiveRoute.WIREGUARD, null))

        // Genuinely offline & disconnected -> Offline & expanded
        assertFalse(RouterConnectionUiPolicy.isConnected(RouterApiBadgeStatus.OFFLINE, ActiveRoute.DISCONNECTED, null))
        assertTrue(RouterConnectionUiPolicy.shouldStartExpanded(RouterApiBadgeStatus.OFFLINE, ActiveRoute.DISCONNECTED, null))
    }
}
