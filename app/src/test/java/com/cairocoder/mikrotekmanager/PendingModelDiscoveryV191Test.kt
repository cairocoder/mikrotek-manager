package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceModelCatalog
import com.cairocoder.mikrotekmanager.data.ModelScanPolicy
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.network.LanModelDiscovery
import com.cairocoder.mikrotekmanager.network.RouterOsRestParser
import com.cairocoder.mikrotekmanager.ui.deviceNeedsTypeCheck
import com.cairocoder.mikrotekmanager.util.DeviceIdentifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingModelDiscoveryV191Test {

    private fun device(
        mac: String,
        ip: String,
        status: DeviceStatus,
        hostName: String = "",
        exactModel: String = "",
        nickname: String = "",
        deviceType: DeviceType = DeviceType.OTHER
    ) = NetworkDevice(
        ip = ip,
        macAddress = mac,
        hostName = hostName,
        nickname = nickname,
        status = status,
        isOnline = true,
        lastSeen = "",
        isStaticLease = false,
        leaseId = null,
        approvedListId = null,
        rejectedListId = null,
        queueId = null,
        downloadBytes = 0L,
        uploadBytes = 0L,
        downloadRateBps = 0L,
        uploadRateBps = 0L,
        maxLimit = "0/0",
        exactModel = exactModel,
        deviceType = deviceType
    )

    @Test
    fun newPendingDeviceBypassesFiveMinuteThrottle() {
        val now = 10_000_000L
        val justScanned = now - 30_000L
        // Within throttle and no new pending -> skip
        assertFalse(ModelScanPolicy.shouldRunAutomaticLanScan(ActiveRoute.LOCAL, now, justScanned, hasNewPending = false))
        // Brand-new pending request -> run immediately even inside the throttle window
        assertTrue(ModelScanPolicy.shouldRunAutomaticLanScan(ActiveRoute.LOCAL, now, justScanned, hasNewPending = true))
        // Remote VPN route can still run unicast probes
        assertTrue(ModelScanPolicy.shouldRunAutomaticLanScan(ActiveRoute.WIREGUARD, now, justScanned, hasNewPending = true))
        // Disconnected -> never
        assertFalse(ModelScanPolicy.shouldRunAutomaticLanScan(ActiveRoute.DISCONNECTED, now, 0L, hasNewPending = true))
        // After interval -> periodic run
        assertTrue(ModelScanPolicy.shouldRunAutomaticLanScan(ActiveRoute.LOCAL, now, now - 6 * 60_000L, hasNewPending = false))
    }

    @Test
    fun detectsNewPendingMacsAndPrioritizesPendingIps() {
        val devices = listOf(
            device("AA:00:00:00:00:01", "192.168.88.10", DeviceStatus.APPROVED),
            device("BB:00:00:00:00:02", "192.168.88.20", DeviceStatus.PENDING),
            device("CC:00:00:00:00:03", "192.168.88.30", DeviceStatus.BLOCKED),
            device("DD:00:00:00:00:04", "192.168.88.40", DeviceStatus.PENDING)
        )
        val fresh = ModelScanPolicy.newPendingMacs(devices, setOf("BB:00:00:00:00:02"))
        assertEquals(setOf("DD:00:00:00:00:04"), fresh)
        val ips = ModelScanPolicy.prioritizeProbeIps(devices)
        assertEquals(listOf("192.168.88.20", "192.168.88.40", "192.168.88.10", "192.168.88.30"), ips)
    }

    @Test
    fun parsesDhcpClassIdClientIdAndServerIncludingActiveVariants() {
        val json = """
          [
            {"address":"192.168.88.50","mac-address":"CC:B1:1A:00:00:01","host-name":"","active-host-name":"Galaxy-A56",
             "class-id":"android-dhcp-15","client-id":"1:cc:b1:1a:0:0:1","server":"defconf","status":"bound"},
            {"address":"192.168.88.51","active-mac-address":"CC:B1:1A:00:00:02","active-class-id":"MSFT 5.0","server":"guest"}
          ]
        """.trimIndent()
        val leases = RouterOsRestParser.parseDhcpLeases(json)
        assertEquals(2, leases.size)
        assertEquals("Galaxy-A56", leases[0].hostName)
        assertEquals("android-dhcp-15", leases[0].classId)
        assertEquals("1:cc:b1:1a:0:0:1", leases[0].clientId)
        assertEquals("defconf", leases[0].server)
        assertEquals("MSFT 5.0", leases[1].classId)
        assertEquals("guest", leases[1].server)

        val (os, type) = DeviceIdentifier.parseClassIdHint("android-dhcp-15")
        assertEquals("Android", os)
        // Raw Option 60 (with Android version) is preserved on the lease for display
        assertTrue(leases[0].classId.endsWith("15"))
        assertEquals(DeviceType.PHONE, type)
    }

    @Test
    fun parsesSamsungSmartViewJson() {
        val json = """
          {"device":{"modelName":"QN65Q80C","name":"[TV] Living Room","type":"Samsung SmartTV","wifiMac":"aa:bb:cc:dd:ee:ff"},
           "name":"[TV] Living Room"}
        """.trimIndent()
        val parsed = LanModelDiscovery.parseSamsungSmartViewJson(json, "192.168.88.60")
        assertNotNull(parsed)
        assertEquals("192.168.88.60", parsed!!.ip)
        assertTrue(parsed.exactModel.startsWith("Samsung"))
        assertTrue(parsed.exactModel.contains("QN65Q80C") || parsed.exactModel.contains("Q80"))
        assertEquals(DeviceType.TV, parsed.deviceType)
        assertEquals("SmartView", parsed.source)

        assertNull(LanModelDiscovery.parseSamsungSmartViewJson("""{"hello":"world"}""", "192.168.88.61"))
        assertNull(LanModelDiscovery.parseSamsungSmartViewJson("", "192.168.88.61"))
    }

    @Test
    fun decodesSamsungShortHostnames() {
        val a56 = DeviceModelCatalog.decodeAny("A56")
        assertNotNull(a56)
        assertEquals("Samsung Galaxy A56", a56!!.marketingName)
        assertEquals(DeviceType.PHONE, a56.deviceType)

        val a56g = DeviceModelCatalog.decodeAny("Galaxy-A56-5G")
        assertEquals("Samsung Galaxy A56 5G", a56g!!.marketingName)

        val s24u = DeviceModelCatalog.decodeAny("S24-Ultra")
        assertNotNull(s24u)
        assertEquals("Samsung Galaxy S24 Ultra", s24u!!.marketingName)

        val tab = DeviceModelCatalog.decodeAny("Tab-S9")
        assertNotNull(tab)
        assertEquals("Samsung Galaxy Tab S9", tab!!.marketingName)
        assertEquals(DeviceType.TABLET, tab.deviceType)

        val fold = DeviceModelCatalog.decodeAny("Z-Fold6")
        assertNotNull(fold)
        assertEquals("Samsung Galaxy Z Fold6", fold!!.marketingName)
    }

    @Test
    fun pendingSamsungWithOnlyOuiVendorEnrichesFromHostnameAndFlagsTypeCheck() {
        // Pending Samsung whose hostname carries the model -> exact model
        val withHost = DeviceIdentifier.identify(
            mac = "CC:B1:1A:00:00:01",
            hostName = "Galaxy-A56",
            classId = "android-dhcp-14",
            nickname = ""
        )
        assertEquals("Samsung Galaxy A56", withHost.exactModel)

        // Pending Samsung with no hostname -> only vendor known (the reported case)
        val ouiOnly = DeviceIdentifier.identify(
            mac = "CC:B1:1A:00:00:02",
            hostName = "",
            classId = "android-dhcp-14",
            nickname = ""
        )
        assertEquals("", ouiOnly.exactModel)
        assertEquals("Samsung", ouiOnly.vendorName)

        val pendingOuiOnly = device("CC:B1:1A:00:00:02", "192.168.88.70", DeviceStatus.PENDING)
            .copy(vendorName = "Samsung", deviceType = DeviceType.PHONE)
        assertTrue(deviceNeedsTypeCheck(pendingOuiOnly))

        val identified = pendingOuiOnly.copy(exactModel = "Samsung Galaxy A56 5G")
        assertFalse(deviceNeedsTypeCheck(identified))
    }
}
