package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceAggregator
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.SafeDnsAndWebBlock
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.RouterApiBadgeStatus
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.network.DemoMikroTikClient
import com.cairocoder.mikrotekmanager.ui.computeRouterBadgeStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeDnsAndWebBlockTest {

    @Test
    fun normalizesDomainsAndRejectsInvalidInputs() {
        assertEquals("reddit.com", SafeDnsAndWebBlock.normalizeDomain("https://www.reddit.com/r/android?sort=top"))
        assertEquals("omegle.com", SafeDnsAndWebBlock.normalizeDomain("  HTTP://Omegle.COM:443/chat "))
        assertEquals("sub.example.co.uk", SafeDnsAndWebBlock.normalizeDomain("sub.example.co.uk"))
        assertNull(SafeDnsAndWebBlock.normalizeDomain(""))
        assertNull(SafeDnsAndWebBlock.normalizeDomain("not a domain"))
        assertNull(SafeDnsAndWebBlock.normalizeDomain("localhost"))
        assertNull(SafeDnsAndWebBlock.normalizeDomain("192.168.88.1"))
    }

    @Test
    fun parsesSafeDnsAndCustomWebBlocksFromRules() {
        val mac = "AA:BB:CC:DD:EE:FF"
        val natRules = listOf(
            NatRule(
                id = "*1",
                chain = "dstnat",
                action = "dst-nat",
                srcAddress = "192.168.88.50",
                protocol = "udp",
                dstPort = "53",
                toAddresses = "1.1.1.3",
                toPorts = "53",
                comment = SafeDnsAndWebBlock.safeDnsUdpComment(mac)
            )
        )
        val filterRules = listOf(
            FirewallRule(
                id = "*2",
                chain = "forward",
                action = "drop",
                comment = SafeDnsAndWebBlock.webBlockComment(mac, "reddit.com"),
                srcAddress = "192.168.88.50",
                protocol = "tcp",
                dstPort = "443",
                tlsHost = "*reddit.com"
            ),
            FirewallRule(
                id = "*3",
                chain = "forward",
                action = "drop",
                comment = SafeDnsAndWebBlock.webBlockComment(mac, "twitch.tv"),
                disabled = true
            )
        )
        assertTrue(SafeDnsAndWebBlock.parseSafeDnsEnabledForMac(mac, natRules, filterRules))
        assertFalse(SafeDnsAndWebBlock.parseSafeDnsEnabledForMac("11:22:33:44:55:66", natRules, filterRules))
        assertEquals(setOf("reddit.com"), SafeDnsAndWebBlock.parseCustomBlockedDomainsForMac(mac, filterRules))
    }

    @Test
    fun repositoryTogglesSafeDnsAndCustomWebsiteOnDemoClient() = runBlocking {
        val demoClient = DemoMikroTikClient()
        val repo = MikroTikRepository { _, _, _ -> demoClient }
        val settings = RouterSettings(demoMode = false, password = "test")
        val snap1 = repo.fetchSnapshot(settings)
        val dev = snap1.devices.first { it.ip.isNotBlank() && it.macAddress.isNotBlank() }

        repo.setDeviceSafeDns(settings, dev, enabled = true)
        val snap2 = repo.fetchSnapshot(settings)
        assertTrue(snap2.devices.first { it.macAddress == dev.macAddress }.safeDnsEnabled)

        repo.setDeviceCustomWebsiteBlock(settings, dev, "https://www.reddit.com/r/all", block = true)
        val snap3 = repo.fetchSnapshot(settings)
        assertTrue(snap3.devices.first { it.macAddress == dev.macAddress }.customBlockedDomains.contains("reddit.com"))

        repo.setDeviceSafeDns(settings, dev, enabled = false)
        repo.setDeviceCustomWebsiteBlock(settings, dev, "reddit.com", block = false)
        val snap4 = repo.fetchSnapshot(settings)
        val after = snap4.devices.first { it.macAddress == dev.macAddress }
        assertFalse(after.safeDnsEnabled)
        assertTrue(after.customBlockedDomains.isEmpty())
    }

    @Test
    fun routerBadgeShowsRetryingOnSingleVpnTransientFailure() {
        assertEquals(
            RouterApiBadgeStatus.RETRYING,
            computeRouterBadgeStatus(ActiveRoute.WIREGUARD, isLoading = false, vpnConnected = true, consecutiveFailures = 1)
        )
        assertEquals(
            RouterApiBadgeStatus.OFFLINE,
            computeRouterBadgeStatus(ActiveRoute.DISCONNECTED, isLoading = false, vpnConnected = true, consecutiveFailures = 2)
        )
        assertEquals(
            RouterApiBadgeStatus.READY,
            computeRouterBadgeStatus(ActiveRoute.LOCAL, isLoading = false, vpnConnected = false, consecutiveFailures = 0)
        )
        assertEquals(
            RouterApiBadgeStatus.SYNCING,
            computeRouterBadgeStatus(ActiveRoute.DISCONNECTED, isLoading = true, vpnConnected = false, consecutiveFailures = 0)
        )
    }
}
