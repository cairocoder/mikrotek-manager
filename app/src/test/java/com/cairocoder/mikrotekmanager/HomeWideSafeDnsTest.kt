
package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.SafeDnsAndWebBlock
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.network.DemoMikroTikClient
import com.cairocoder.mikrotekmanager.network.MikroTikClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWideSafeDnsTest {

    /** Counts router API calls while delegating to the demo router. */
    private class CountingClient(private val inner: DemoMikroTikClient = DemoMikroTikClient()) : MikroTikClient by inner {
        var calls = 0
        val homeWideNat = mutableListOf<Triple<String, String, String>>() // subnet, protocol, dstNot
        override suspend fun getRouterInfo(): RouterInfo { calls++; return inner.getRouterInfo() }
        override suspend fun getDhcpLeases(): List<DhcpLease> { calls++; return inner.getDhcpLeases() }
        override suspend fun getAddressLists(): List<AddressListEntry> { calls++; return inner.getAddressLists() }
        override suspend fun getSimpleQueues(): List<SimpleQueueEntry> { calls++; return inner.getSimpleQueues() }
        override suspend fun getFirewallRules(): List<FirewallRule> { calls++; return inner.getFirewallRules() }
        override suspend fun getNeighbors(): List<NeighborEntry> { calls++; return inner.getNeighbors() }
        override suspend fun getNatRules(): List<NatRule> { calls++; return inner.getNatRules() }
        override suspend fun removeNatRule(ruleId: String) { calls++; inner.removeNatRule(ruleId) }
        override suspend fun removeFirewallFilterRule(ruleId: String) { calls++; inner.removeFirewallFilterRule(ruleId) }
        override suspend fun addDotDropRule(srcAddress: String, comment: String, placeBeforeId: String?) {
            calls++; inner.addDotDropRule(srcAddress, comment, placeBeforeId)
        }
        override suspend fun addSafeDnsNatRule(srcAddress: String, protocol: String, toAddress: String, comment: String) {
            calls++; inner.addSafeDnsNatRule(srcAddress, protocol, toAddress, comment)
        }
        override suspend fun addHomeWideSafeDnsNatRule(srcSubnet: String, protocol: String, toAddress: String, comment: String, dstAddressNot: String) {
            calls++
            homeWideNat.add(Triple(srcSubnet, protocol, dstAddressNot))
            inner.addHomeWideSafeDnsNatRule(srcSubnet, protocol, toAddress, comment, dstAddressNot)
        }
        suspend fun nat() = inner.getNatRules()
        suspend fun filter() = inner.getFirewallRules()
    }

    private val settings = RouterSettings(demoMode = false, password = "test")

    @Test
    fun homeWideCommentsAndParsing() {
        assertEquals("mikroguard:safedns:homewide:udp", SafeDnsAndWebBlock.HOMEWIDE_UDP_COMMENT)
        assertEquals("mikroguard:safedns:homewide:tcp", SafeDnsAndWebBlock.HOMEWIDE_TCP_COMMENT)
        assertEquals("mikroguard:safedns:homewide:dot", SafeDnsAndWebBlock.HOMEWIDE_DOT_COMMENT)
        assertTrue(SafeDnsAndWebBlock.isHomeWideSafeDnsComment(" MikroGuard:SafeDNS:HomeWide:UDP "))
        assertFalse(SafeDnsAndWebBlock.isHomeWideSafeDnsComment(SafeDnsAndWebBlock.safeDnsUdpComment("AA:BB:CC:DD:EE:FF")))
        assertTrue(SafeDnsAndWebBlock.isPerDeviceSafeDnsComment(SafeDnsAndWebBlock.safeDnsDotComment("AA:BB:CC:DD:EE:FF")))
        assertFalse(SafeDnsAndWebBlock.isPerDeviceSafeDnsComment(SafeDnsAndWebBlock.HOMEWIDE_DOT_COMMENT))
        assertFalse(SafeDnsAndWebBlock.isPerDeviceSafeDnsComment("some other rule"))

        val nat = listOf(NatRule(id = "*1", chain = "dstnat", action = "dst-nat", comment = SafeDnsAndWebBlock.HOMEWIDE_UDP_COMMENT))
        assertTrue(SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(nat, emptyList()))
        assertFalse(SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(nat.map { it.copy(disabled = true) }, emptyList()))
        val perDeviceOnly = listOf(NatRule(id = "*2", chain = "dstnat", action = "dst-nat", comment = SafeDnsAndWebBlock.safeDnsUdpComment("AA:BB:CC:DD:EE:FF")))
        assertFalse(SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(perDeviceOnly, emptyList()))
        val dot = listOf(FirewallRule(id = "*3", chain = "forward", action = "drop", comment = SafeDnsAndWebBlock.HOMEWIDE_DOT_COMMENT))
        assertTrue(SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(emptyList(), dot))
        assertFalse(SafeDnsAndWebBlock.parseHomeWideSafeDnsEnabled(emptyList(), emptyList()))
    }

    @Test
    fun derivesLanSubnetFromRouterLanIpThenDevicesThenFallback() {
        assertEquals("192.168.88.0/24", SafeDnsAndWebBlock.deriveLanSubnet("192.168.88.1"))
        assertEquals("192.168.1.0/24", SafeDnsAndWebBlock.deriveLanSubnet("192.168.1.1", listOf("10.0.0.5")))
        assertEquals("10.20.30.0/24", SafeDnsAndWebBlock.deriveLanSubnet("10.20.30.1"))
        // Remote host / hostname in settings -> use approved devices' most common /24
        assertEquals(
            "192.168.5.0/24",
            SafeDnsAndWebBlock.deriveLanSubnet("home.example.sn.mynetname.net", listOf("192.168.5.10", "192.168.5.11", "192.168.9.2"))
        )
        assertEquals("192.168.0.0/16", SafeDnsAndWebBlock.deriveLanSubnet("", emptyList()))
        assertEquals("192.168.0.0/16", SafeDnsAndWebBlock.deriveLanSubnet("8.8.8.8", listOf("1.2.3.4")))
    }

    @Test
    fun homeWideOnUsesAtMostFiveCallsAndCreatesThreeSubnetRules() = runBlocking {
        val client = CountingClient()
        val repo = MikroTikRepository { _, _, _ -> client }
        client.calls = 0
        val on = repo.setHomeWideSafeDns(settings, enabled = true, lanSubnet = "192.168.88.0/24")
        assertTrue(on)
        assertTrue("calls=" + client.calls, client.calls <= 5)
        assertEquals(5, client.calls)

        assertEquals(
            listOf(
                Triple("192.168.88.0/24", "udp", "!1.1.1.3"),
                Triple("192.168.88.0/24", "tcp", "!1.1.1.3")
            ),
            client.homeWideNat
        )
        val hwNat = client.nat().filter { SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) }
        assertEquals(2, hwNat.size)
        assertTrue(hwNat.all { it.toAddresses == "1.1.1.3" && it.srcAddress == "192.168.88.0/24" })
        val hwFilter = client.filter().filter { SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) }
        assertEquals(1, hwFilter.size)
        assertEquals("192.168.88.0/24", hwFilter[0].srcAddress)
        assertEquals("853", hwFilter[0].dstPort)

        assertTrue(repo.fetchSnapshot(settings).homeWideSafeDnsEnabled)

        // Idempotent: turning ON again adds nothing (only the 2 reads)
        client.calls = 0
        repo.setHomeWideSafeDns(settings, enabled = true, lanSubnet = "192.168.88.0/24")
        assertEquals(2, client.calls)
        assertEquals(2, client.nat().count { SafeDnsAndWebBlock.isHomeWideSafeDnsComment(it.comment) })
    }

    @Test
    fun homeWideOffRemovesRouterWideAndLeftoverPerDeviceRulesWithoutPerDeviceFetches() = runBlocking {
        val client = CountingClient()
        val repo = MikroTikRepository { _, _, _ -> client }
        val snap = repo.fetchSnapshot(settings)
        val approved = snap.devices.filter { it.status == com.cairocoder.mikrotekmanager.model.DeviceStatus.APPROVED && it.macAddress.isNotBlank() && it.ip.isNotBlank() }
        assertTrue(approved.size >= 3)
        // Simulate leftovers from v1.9.1/v1.9.2 per-device home-wide
        for (d in approved) repo.setDeviceSafeDns(settings, d, enabled = true)
        repo.setHomeWideSafeDns(settings, enabled = true, lanSubnet = "192.168.88.0/24")
        assertTrue(client.nat().any { SafeDnsAndWebBlock.isPerDeviceSafeDnsComment(it.comment) })

        client.calls = 0
        val off = repo.setHomeWideSafeDns(settings, enabled = false, lanSubnet = "192.168.88.0/24")
        assertFalse(off)
        // 2 reads + removals only; never re-fetches per device
        val removals = client.nat().size + client.filter().size
        assertTrue("calls=" + client.calls, client.calls <= 2 + 3 + approved.size * 3 + 2)
        assertTrue(client.nat().none { it.comment.startsWith(SafeDnsAndWebBlock.SAFEDNS_PREFIX) })
        assertTrue(client.filter().none { it.comment.startsWith(SafeDnsAndWebBlock.SAFEDNS_PREFIX) })
        val after = repo.fetchSnapshot(settings)
        assertFalse(after.homeWideSafeDnsEnabled)
        assertTrue(after.devices.none { it.safeDnsEnabled })
        assertTrue(removals >= 0)
    }

    @Test
    fun categoryBulkSafeDnsFetchesRuleListsOnce() = runBlocking {
        val client = CountingClient()
        val repo = MikroTikRepository { _, _, _ -> client }
        val snap = repo.fetchSnapshot(settings)
        val approved = snap.devices.filter { it.status == com.cairocoder.mikrotekmanager.model.DeviceStatus.APPROVED && it.macAddress.isNotBlank() && it.ip.isNotBlank() }
        val category = com.cairocoder.mikrotekmanager.data.DeviceCategoryStore.DEFAULT_CATEGORIES.first().copy(
            safeDnsAdultBlock = true, blockedApps = emptySet(), customBlockedDomains = emptySet()
        )
        client.calls = 0
        repo.applyCategoryRestrictionsToDevices(settings, approved, category)
        // 1 NAT read + 1 filter read + 3 adds per device
        assertEquals(2 + approved.size * 3, client.calls)
        val after = repo.fetchSnapshot(settings)
        assertTrue(approved.all { d -> after.devices.first { it.macAddress == d.macAddress }.safeDnsEnabled })
    }
}
