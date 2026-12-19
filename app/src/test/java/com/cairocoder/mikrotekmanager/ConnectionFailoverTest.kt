package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.network.MikroTikClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class ConnectionFailoverTest {

    @Test
    fun defaultSettingsMatchLiveRouterAndOpenVpn() {
        val s = RouterSettings()
        assertEquals("192.168.88.1", s.localHost)
        assertEquals("10.10.20.1", s.wireguardHost)
        assertEquals(80, s.port)
        assertFalse(s.useTls)
        assertEquals(RouterProtocol.REST_V7, s.protocol)
        assertEquals(ConnectionMode.AUTO, s.connectionMode)
        assertEquals("mikrotek_app", s.username)
        assertEquals("", s.password)
        assertFalse(s.demoMode)
    }

    @Test
    fun resolveCandidatesHonorsModeAndDeduplicates() {
        val auto = RouterSettings(localHost = "192.168.88.1", wireguardHost = "10.10.20.1", connectionMode = ConnectionMode.AUTO)
        assertEquals(
            listOf(ActiveRoute.LOCAL to "192.168.88.1", ActiveRoute.WIREGUARD to "10.10.20.1"),
            MikroTikRepository.resolveCandidates(auto)
        )

        val localOnly = auto.copy(connectionMode = ConnectionMode.LOCAL)
        assertEquals(
            listOf(ActiveRoute.LOCAL to "192.168.88.1"),
            MikroTikRepository.resolveCandidates(localOnly)
        )

        val vpnOnly = auto.copy(connectionMode = ConnectionMode.WIREGUARD)
        assertEquals(
            listOf(ActiveRoute.WIREGUARD to "10.10.20.1"),
            MikroTikRepository.resolveCandidates(vpnOnly)
        )

        val sameHost = auto.copy(wireguardHost = "192.168.88.1")
        assertEquals(1, MikroTikRepository.resolveCandidates(sameHost).size)
    }

    @Test
    fun blankPasswordShowsCleanArabicPromptWithoutCrashing() = runTest {
        val repo = MikroTikRepository()
        val settings = RouterSettings(demoMode = false, password = "")
        try {
            repo.fetchSnapshot(settings)
            fail("Expected IllegalStateException for blank password")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("mikrotek_app"))
            assertTrue(e.message!!.contains("الإعدادات"))
        }
    }

    @Test
    fun autoModeFailsOverFromLanToOpenVpnHost() = runTest {
        val triedHosts = mutableListOf<String>()
        val repo = MikroTikRepository { _, host, _ ->
            triedHosts.add(host)
            if (host == "192.168.88.1") {
                FailingClient("LAN unreachable off-network")
            } else {
                FakeLiveClient()
            }
        }

        val settings = RouterSettings(
            localHost = "192.168.88.1",
            wireguardHost = "10.10.20.1",
            connectionMode = ConnectionMode.AUTO,
            password = "test-only-not-real",
            demoMode = false
        )

        val info = repo.testConnection(settings)
        assertEquals(listOf("192.168.88.1", "10.10.20.1"), triedHosts)
        assertEquals(ActiveRoute.WIREGUARD, info.activeRoute)
        assertEquals("10.10.20.1", info.connectedHost)
        assertEquals("hEX", info.identity)
    }

    private class FailingClient(private val reason: String) : MikroTikClient {
        private fun failNow(): Nothing = throw IOException(reason)
        override suspend fun getRouterInfo(): RouterInfo = failNow()
        override suspend fun getDhcpLeases(): List<DhcpLease> = failNow()
        override suspend fun getAddressLists(): List<AddressListEntry> = failNow()
        override suspend fun getSimpleQueues(): List<SimpleQueueEntry> = failNow()
        override suspend fun getFirewallRules(): List<FirewallRule> = failNow()
        override suspend fun makeLeaseStatic(leaseId: String) = failNow()
        override suspend fun updateLeaseComment(leaseId: String, comment: String) = failNow()
        override suspend fun addAddressListEntry(list: String, address: String, comment: String) = failNow()
        override suspend fun removeAddressListEntry(entryId: String) = failNow()
        override suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String) = failNow()
        override suspend fun updateSimpleQueue(queueId: String, maxLimit: String?, comment: String?) = failNow()
        override suspend fun resetSimpleQueueCounters(queueId: String) = failNow()
        override suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean) = failNow()
    }

    private class FakeLiveClient : MikroTikClient {
        override suspend fun getRouterInfo() = RouterInfo(identity = "hEX", boardName = "hEX", version = "7.25.3")
        override suspend fun getDhcpLeases() = emptyList<DhcpLease>()
        override suspend fun getAddressLists() = emptyList<AddressListEntry>()
        override suspend fun getSimpleQueues() = emptyList<SimpleQueueEntry>()
        override suspend fun getFirewallRules() = emptyList<FirewallRule>()
        override suspend fun makeLeaseStatic(leaseId: String) {}
        override suspend fun updateLeaseComment(leaseId: String, comment: String) {}
        override suspend fun addAddressListEntry(list: String, address: String, comment: String) {}
        override suspend fun removeAddressListEntry(entryId: String) {}
        override suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String) {}
        override suspend fun updateSimpleQueue(queueId: String, maxLimit: String?, comment: String?) {}
        override suspend fun resetSimpleQueueCounters(queueId: String) {}
        override suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean) {}
    }
}
