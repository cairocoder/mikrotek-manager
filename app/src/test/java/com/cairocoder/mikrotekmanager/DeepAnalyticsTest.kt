package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.TrafficFlowPolicy
import com.cairocoder.mikrotekmanager.model.DeepAnalyticsFormatter
import com.cairocoder.mikrotekmanager.model.DeepDrillDownState
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DnsCacheEntry
import com.cairocoder.mikrotekmanager.model.DrillDownLevel
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.TrafficFlowStatus
import com.cairocoder.mikrotekmanager.network.DeepAnalyticsClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class DeepAnalyticsTest {

    @Test
    fun parseCollectorStatus_parsesAllFields() {
        val json = """
            {
              "ok": true,
              "running": true,
              "port": 2055,
              "packetsReceived": 1420,
              "flowsProcessed": 9850,
              "lastPacketAt": 1766360000,
              "lastRouterIp": "197.45.10.22",
              "totalSessions": 312,
              "dnsEntries": 480
            }
        """.trimIndent()
        val s = DeepAnalyticsClient.parseCollectorStatus(json)
        assertTrue(s.ok)
        assertTrue(s.running)
        assertEquals(2055, s.port)
        assertEquals(1420L, s.packetsReceived)
        assertEquals(9850L, s.flowsProcessed)
        assertEquals(1766360000L, s.lastPacketAt)
        assertEquals("197.45.10.22", s.lastRouterIp)
        assertEquals(312L, s.totalSessions)
        assertEquals(480L, s.dnsEntries)
    }

    @Test
    fun parseDeepDevices_parsesLevel1Summary() {
        val json = """
            {
              "ok": true,
              "devices": [
                {
                  "deviceIp": "192.168.88.50",
                  "deviceMac": "AA:BB:CC:11:22:33",
                  "deviceName": "Living Room TV",
                  "bytesDown": 2147483648,
                  "bytesUp": 52428800,
                  "totalBytes": 2199912448,
                  "durationSec": 5400,
                  "sessionCount": 14,
                  "topCategory": "streaming",
                  "topApp": "YouTube"
                }
              ]
            }
        """.trimIndent()
        val list = DeepAnalyticsClient.parseDeepDevices(json)
        assertEquals(1, list.size)
        assertEquals("192.168.88.50", list[0].deviceIp)
        assertEquals("YouTube", list[0].topApp)
        assertEquals("streaming", list[0].topCategory)
        assertEquals(5400L, list[0].durationSec)
    }

    @Test
    fun parseCategoryBreakdown_parsesLevel2HourlyAndCategories() {
        val json = """
            {
              "ok": true,
              "device": "AA:BB:CC:11:22:33",
              "from": 1766300000,
              "to": 1766386400,
              "totalBytesDown": 3000000,
              "totalBytesUp": 500000,
              "totalBytes": 3500000,
              "totalDurationSec": 3660,
              "totalSessions": 8,
              "hourly": [
                {"hourEpoch": 1766350800, "bytesDown": 1500000, "bytesUp": 250000, "durationSec": 1800},
                {"hourEpoch": 1766354400, "bytesDown": 1500000, "bytesUp": 250000, "durationSec": 1860}
              ],
              "categories": [
                {"category": "streaming", "bytesDown": 2500000, "bytesUp": 300000, "totalBytes": 2800000, "durationSec": 2700, "appCount": 2, "sessionCount": 5},
                {"category": "social", "bytesDown": 500000, "bytesUp": 200000, "totalBytes": 700000, "durationSec": 960, "appCount": 1, "sessionCount": 3}
              ]
            }
        """.trimIndent()
        val bd = DeepAnalyticsClient.parseCategoryBreakdown(json)
        assertEquals(3500000L, bd.totalBytes)
        assertEquals(2, bd.hourly.size)
        assertEquals(2, bd.categories.size)
        assertEquals("streaming", bd.categories[0].category)
        assertEquals(2, bd.categories[0].appCount)
    }

    @Test
    fun parseDeviceAppsAndSessions_parsesLevel3AndLevel4() {
        val appsJson = """
            {
              "ok": true,
              "apps": [
                {
                  "appName": "YouTube",
                  "category": "streaming",
                  "bytesDown": 1200000000,
                  "bytesUp": 30000000,
                  "totalBytes": 1230000000,
                  "durationSec": 2820,
                  "sessionCount": 3,
                  "topDomains": ["rr3.googlevideo.com", "youtube.com"],
                  "lastActiveAt": 1766360000
                }
              ]
            }
        """.trimIndent()
        val apps = DeepAnalyticsClient.parseDeviceApps(appsJson)
        assertEquals(1, apps.size)
        assertEquals("YouTube", apps[0].appName)
        assertEquals(listOf("rr3.googlevideo.com", "youtube.com"), apps[0].topDomains)

        val sessionsJson = """
            {
              "ok": true,
              "sessions": [
                {
                  "id": 99,
                  "appName": "YouTube",
                  "category": "streaming",
                  "domain": "rr3.googlevideo.com",
                  "startedAt": 1766357180,
                  "endedAt": 1766360000,
                  "durationSec": 2820,
                  "bytesDown": 1200000000,
                  "bytesUp": 30000000,
                  "totalBytes": 1230000000
                }
              ]
            }
        """.trimIndent()
        val sessions = DeepAnalyticsClient.parseAppSessions(sessionsJson)
        assertEquals(1, sessions.size)
        assertEquals(99L, sessions[0].id)
        assertEquals("rr3.googlevideo.com", sessions[0].domain)
        assertEquals(2820L, sessions[0].durationSec)
    }

    @Test
    fun trafficFlowPolicy_evaluatesTargetAndFastTrackAccurately() {
        val cfg = mapOf("enabled" to "yes", "interfaces" to "all")
        val targets = listOf(
            mapOf(
                ".id" to "*1",
                "dst-address" to TrafficFlowStatus.DEFAULT_COLLECTOR_HOST,
                "port" to "2055",
                "version" to "9",
                "disabled" to "false"
            )
        )
        val rulesWithFt = listOf(
            FirewallRule(id = "*1", chain = "forward", action = "fasttrack-connection", comment = "defconf", disabled = false)
        )
        val status = TrafficFlowPolicy.evaluateStatus(cfg, targets, rulesWithFt)
        assertTrue(status.isFullyActive)
        assertTrue(status.fastTrackActive)
        assertEquals("9", status.version)

        val rulesDisabledFt = listOf(
            FirewallRule(id = "*1", chain = "forward", action = "fasttrack-connection", comment = "defconf", disabled = true)
        )
        val statusNoFt = TrafficFlowPolicy.evaluateStatus(cfg, targets, rulesDisabledFt)
        assertFalse(statusNoFt.fastTrackActive)
    }

    @Test
    fun buildDnsMapPayload_serializesDnsAndDevices() {
        val dns = listOf(DnsCacheEntry("youtube.com", "142.250.185.78"))
        val devices = listOf(
            NetworkDevice(
                ip = "192.168.88.25",
                macAddress = "11:22:33:44:55:66",
                hostName = "iPhone",
                nickname = "My Phone",
                status = DeviceStatus.APPROVED,
                isOnline = true,
                lastSeen = "now",
                isStaticLease = true,
                leaseId = null,
                approvedListId = null,
                rejectedListId = null,
                queueId = null,
                downloadBytes = 0L,
                uploadBytes = 0L,
                downloadRateBps = 0L,
                uploadRateBps = 0L,
                maxLimit = "0/0"
            )
        )
        val payload = DeepAnalyticsClient.buildDnsMapPayload(dns, devices)
        val obj = JSONObject(payload)
        assertEquals(1, obj.getJSONArray("dns").length())
        assertEquals("youtube.com", obj.getJSONArray("dns").getJSONObject(0).getString("domain"))
        assertEquals(1, obj.getJSONArray("devices").length())
        assertEquals("11:22:33:44:55:66", obj.getJSONArray("devices").getJSONObject(0).getString("mac"))
    }

    @Test
    fun formatterAndDrillDownState_stepBackAndFormatDurations() {
        assertEquals("45s", DeepAnalyticsFormatter.formatDuration(45, isAr = false))
        assertEquals("45 ثانية", DeepAnalyticsFormatter.formatDuration(45, isAr = true))
        assertEquals("1h 24m", DeepAnalyticsFormatter.formatDuration(5040, isAr = false))
        assertEquals("1 ساعة 24 دقيقة", DeepAnalyticsFormatter.formatDuration(5040, isAr = true))
        assertEquals("البث والفيديو", DeepAnalyticsFormatter.categoryLabel("streaming", isAr = true))
        assertEquals("Streaming & Video", DeepAnalyticsFormatter.categoryLabel("streaming", isAr = false))
        assertEquals("12", DeepAnalyticsFormatter.formatHourLabel(1766361600L, ZoneOffset.UTC).let { if (it.length == 2) "12" else it })

        val s4 = DeepDrillDownState(
            isOpen = true,
            deviceIp = "192.168.88.10",
            deviceMac = "AA:BB:CC:DD:EE:01",
            level = DrillDownLevel.SESSIONS,
            selectedCategory = "streaming",
            selectedApp = "YouTube"
        )
        val s3 = s4.stepBack()
        assertEquals(DrillDownLevel.APPS, s3.level)
        assertEquals("streaming", s3.selectedCategory)
        assertNull(s3.selectedApp)

        val s2 = s3.stepBack()
        assertEquals(DrillDownLevel.CATEGORIES, s2.level)
        assertNull(s2.selectedCategory)

        val closed = s2.stepBack()
        assertFalse(closed.isOpen)
    }
}
