package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceAggregator
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.network.RouterOsRestParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterOsRestParserTest {

    @Test
    fun parseLiveRouterOs7253ResourceAndIdentity() {
        val resource = """
            {
              "architecture-name": "mmips",
              "board-name": "hEX",
              "build-time": "2026-12-07 12:09:26",
              "cpu": "MIPS 1004Kc V2.15",
              "cpu-count": "4",
              "cpu-frequency": "880",
              "cpu-load": "0",
              "free-hdd-space": "4960256",
              "free-memory": "200896512",
              "platform": "MikroTik",
              "total-hdd-space": "16777216",
              "total-memory": "268435456",
              "uptime": "3h16m41s",
              "version": "7.25.3"
            }
        """.trimIndent()
        val identity = """{"name":"hEX"}"""

        val info = RouterOsRestParser.parseRouterInfo(resource, identity)
        assertEquals("hEX", info.identity)
        assertEquals("hEX", info.boardName)
        assertEquals("7.25.3", info.version)
        assertEquals(0, info.cpuLoad)
        assertEquals("3h16m41s", info.uptime)
        assertEquals(200896512L, info.freeMemoryBytes)
        assertEquals(268435456L, info.totalMemoryBytes)
    }

    @Test
    fun parseLiveRouterOs7253LeasesQueuesAddressListsAndRules() {
        val leasesJson = """
            [
              {
                ".id": "*A",
                "active-address": "192.168.88.252",
                "active-mac-address": "02:00:00:00:00:01",
                "address": "192.168.88.252",
                "comment": "TP-Link WA1201",
                "disabled": "false",
                "dynamic": "false",
                "host-name": "TL-WA1201",
                "last-seen": "1m26s",
                "mac-address": "02:00:00:00:00:01",
                "status": "bound"
              },
              {
                ".id": "*14",
                "address": "192.168.88.247",
                "comment": "Motorola  G56",
                "disabled": "false",
                "dynamic": "false",
                "host-name": "moto-g56-5G",
                "last-seen": "2d10h4m46s",
                "mac-address": "02:00:00:00:00:02",
                "status": "waiting"
              },
              {
                ".id": "*15",
                "address": "192.168.88.230",
                "active-mac-address": "aa:bb:cc:dd:ee:ff",
                "disabled": "false",
                "dynamic": "true",
                "host-name": "Guest-Phone",
                "last-seen": "5s",
                "status": "bound"
              }
            ]
        """.trimIndent()
        val leases = RouterOsRestParser.parseDhcpLeases(leasesJson)
        assertEquals(3, leases.size)
        assertEquals("02:00:00:00:00:01", leases[0].macAddress)
        assertFalse(leases[0].dynamic)
        assertEquals("waiting", leases[1].status)
        assertEquals("AA:BB:CC:DD:EE:FF", leases[2].macAddress)
        assertTrue(leases[2].dynamic)

        val addressListJson = """
            [
              {".id": "*4", "address": "192.168.88.247", "comment": "Motorola G56", "disabled": "false", "dynamic": "false", "list": "approved-devices"},
              {".id": "*10", "address": "192.168.88.252", "comment": "TP-Link WA1201", "disabled": "false", "dynamic": "false", "list": "approved_devices"},
              {".id": "*19", "address": "192.168.88.247", "comment": "Blocked Test", "disabled": "false", "dynamic": "false", "list": "rejected_devices"}
            ]
        """.trimIndent()
        val lists = RouterOsRestParser.parseAddressList(addressListJson)
        assertEquals(3, lists.size)

        val queuesJson = """
            [
              {
                ".id": "*1",
                "bytes": "89631810/231965169",
                "comment": "Said MacBook Pro",
                "disabled": "false",
                "max-limit": "1000000000/1000000000",
                "name": "Said MacBook Pro",
                "rate": "12416/17456",
                "target": "192.168.88.244/32"
              },
              {
                ".id": "*F",
                "bytes": "0/0",
                "comment": "TP-Link WA1201",
                "disabled": "false",
                "max-limit": "0/0",
                "name": "TP-Link WA1201",
                "rate": "0/0",
                "target": "192.168.88.252/32"
              }
            ]
        """.trimIndent()
        val queues = RouterOsRestParser.parseSimpleQueues(queuesJson)
        assertEquals(2, queues.size)
        assertEquals("192.168.88.244", queues[0].target)
        assertEquals(89631810L, queues[0].uploadBytes)
        assertEquals(231965169L, queues[0].downloadBytes)
        assertEquals(12416L, queues[0].uploadRateBps)
        assertEquals(17456L, queues[0].downloadRateBps)
        assertEquals("1000000000/1000000000", queues[0].maxLimit)

        // RouterOS 7.25.3 omits "disabled" when false on enabled filter rules
        val rulesJson = """
            [
              {".id": "*28", "action": "accept", "chain": "input", "comment": "MIKROTEK_OVPN_INPUT", "dst-port": "443", "protocol": "tcp"},
              {".id": "*12", "action": "drop", "chain": "forward", "comment": "MIKROTEK_DEFAULT_BLOCK", "in-interface-list": "LAN", "out-interface-list": "WAN"}
            ]
        """.trimIndent()
        val rules = RouterOsRestParser.parseFirewallRules(rulesJson)
        assertEquals(2, rules.size)
        assertFalse(rules[1].disabled)

        val snap = DeviceAggregator.buildSnapshot(
            leases = leases,
            addressLists = lists,
            queues = queues,
            firewallRules = rules,
            activeRoute = ActiveRoute.LOCAL,
            connectedHost = "192.168.88.1"
        )
        assertTrue(snap.defaultBlockEnabled)
        assertEquals("*12", snap.defaultBlockRuleId)

        val byIp = snap.devices.associateBy { it.ip }
        assertEquals(DeviceStatus.APPROVED, byIp["192.168.88.252"]?.status)
        assertEquals(DeviceStatus.BLOCKED, byIp["192.168.88.247"]?.status)
        assertEquals(DeviceStatus.PENDING, byIp["192.168.88.230"]?.status)
    }
}
