package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceAggregator
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersAndAggregatorTest {

    @Test
    fun formatBytesAndRates() {
        assertEquals("0 B", Formatters.formatBytes(0))
        assertEquals("512 B", Formatters.formatBytes(512))
        assertEquals("1.5 KB", Formatters.formatBytes(1536))
        assertEquals("2.00 MB", Formatters.formatBytes(2L * 1024L * 1024L))
        assertEquals("1.50 GB", Formatters.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))

        assertEquals("500 bps", Formatters.formatRateBps(500))
        assertEquals("128.0 Kbps", Formatters.formatRateBps(128_000))
        assertEquals("12.50 Mbps", Formatters.formatRateBps(12_500_000))
    }

    @Test
    fun parsePairsAndNormalizeIp() {
        assertEquals(1000L to 5_000_000L, Formatters.parseLongPair("1k/5M"))
        assertEquals("192.168.88.50", Formatters.normalizeIp("192.168.88.50/32"))
        assertEquals("موبايل سعيد", Formatters.extractNickname("A4:83:E7:21:4C:11 | موبايل سعيد"))
        assertEquals("غير محدود", Formatters.formatMaxLimit("0/0"))
        assertEquals("10M", Formatters.formatMaxLimit("10M/10M"))
    }

    @Test
    fun aggregatorClassifiesPendingApprovedAndBlocked() {
        val leases = listOf(
            DhcpLease("*1", "192.168.88.10", "AA:BB:CC:00:00:01", "Said-Phone", "سعيد", "bound", false),
            DhcpLease("*2", "192.168.88.20", "AA:BB:CC:00:00:02", "New-Guest", "", "bound", true),
            DhcpLease("*3", "192.168.88.30", "AA:BB:CC:00:00:03", "Bad-Device", "", "bound", true)
        )
        val lists = listOf(
            AddressListEntry("*A1", "approved_devices", "192.168.88.10", "AA:BB:CC:00:00:01 | سعيد"),
            AddressListEntry("*R1", "rejected_devices", "192.168.88.30", "blocked")
        )
        val queues = listOf(
            SimpleQueueEntry("*Q1", "dev-192.168.88.10", "192.168.88.10", 100L, 900L, 10L, 90L, "0/0")
        )
        val rules = listOf(
            FirewallRule("*F9", "forward", "drop", "MIKROTEK_DEFAULT_BLOCK", false)
        )

        val snap = DeviceAggregator.buildSnapshot(
            leases = leases,
            addressLists = lists,
            queues = queues,
            firewallRules = rules,
            activeRoute = ActiveRoute.LOCAL,
            connectedHost = "192.168.88.1"
        )

        assertTrue(snap.defaultBlockEnabled)
        assertEquals("*F9", snap.defaultBlockRuleId)
        val byIp = snap.devices.associateBy { it.ip }
        assertEquals(DeviceStatus.APPROVED, byIp["192.168.88.10"]?.status)
        assertEquals(1000L, byIp["192.168.88.10"]?.totalBytes)
        assertEquals(DeviceStatus.PENDING, byIp["192.168.88.20"]?.status)
        assertEquals(DeviceStatus.BLOCKED, byIp["192.168.88.30"]?.status)
    }
}
