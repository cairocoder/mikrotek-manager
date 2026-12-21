package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.network.RouterOsRestParser
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.DeviceIdentifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceIdentifierTest {

    @Test
    fun identifiesSamsungEzvizAndTpLinkByOuiPrefix() {
        val samsung = DeviceIdentifier.identify(
            mac = "CC:B1:1A:00:00:01",
            hostName = "localhost",
            classId = "android-dhcp-14",
            nickname = ""
        )
        assertEquals("Samsung", samsung.vendorName)
        assertEquals("Android", samsung.osHint)
        assertEquals("Samsung (Android)", samsung.displayName)
        assertEquals(DeviceType.PHONE, samsung.deviceType)
        assertFalse(samsung.isRandomizedMac)

        val ezviz = DeviceIdentifier.identify(
            mac = "C0:E7:BF:00:00:02",
            hostName = "",
            classId = "",
            nickname = ""
        )
        assertEquals("EZVIZ", ezviz.vendorName)
        assertEquals(DeviceType.IOT, ezviz.deviceType)
        assertEquals("EZVIZ Device", ezviz.displayName)

        val tplink = DeviceIdentifier.identify(
            mac = "00:5F:67:00:00:03",
            hostName = "unknown",
            classId = "",
            nickname = ""
        )
        assertEquals("TP-Link", tplink.vendorName)
        assertEquals(DeviceType.IOT, tplink.deviceType)
    }

    @Test
    fun detectsRandomizedPrivateWifiMacAndWindowsClassId() {
        // 0x1A = 0001_1010 -> bit 1 (0x02) set, bit 0 (0x01) clear => locally administered unicast
        val priv = DeviceIdentifier.identify(
            mac = "1A:00:11:22:33:44",
            hostName = "localhost",
            classId = "",
            nickname = ""
        )
        assertTrue(priv.isRandomizedMac)
        assertEquals(DeviceType.PHONE, priv.deviceType)
        assertTrue(DeviceIdentifier.localizedFallbackName(priv, AppLanguage.AR).contains("Private Wi-Fi"))
        assertEquals("Mobile (Private Wi-Fi)", DeviceIdentifier.localizedFallbackName(priv, AppLanguage.EN))
        assertEquals("آيفون / جهاز أبل غالباً", priv.recommendedNameAr)
        assertEquals("Likely iPhone / Apple", priv.recommendedNameEn)

        val androidPriv = DeviceIdentifier.identify(
            mac = "2E:11:22:33:44:55",
            hostName = "",
            classId = "android-dhcp-15",
            nickname = ""
        )
        assertTrue(androidPriv.isRandomizedMac)
        assertEquals("موبايل أندرويد (Private Wi-Fi)", androidPriv.recommendedNameAr)
        assertEquals("Android Phone (Private Wi-Fi)", androidPriv.recommendedNameEn)

        val winPc = DeviceIdentifier.identify(
            mac = "00:1B:21:00:00:05",
            hostName = "",
            classId = "MSFT 5.0",
            nickname = ""
        )
        assertEquals("Windows", winPc.osHint)
        assertEquals(DeviceType.LAPTOP, winPc.deviceType)
    }

    @Test
    fun customUserNicknameAlwaysWins() {
        val custom = DeviceIdentifier.identify(
            mac = "CC:B1:1A:00:00:01",
            hostName = "Galaxy-S24",
            classId = "android-dhcp-14",
            nickname = "Office Phone"
        )
        assertEquals("Office Phone", custom.displayName)
    }

    @Test
    fun classifiesOnlineVendorsAndGeneratesRecommendations() {
        val xiaomi = DeviceIdentifier.identify(
            mac = "00:AA:11:22:33:44",
            hostName = "",
            classId = "",
            nickname = "",
            onlineVendorName = "Xiaomi Communications Co Ltd"
        )
        assertEquals("Xiaomi", xiaomi.vendorName)
        assertEquals(DeviceType.PHONE, xiaomi.deviceType)
        assertEquals("موبايل Xiaomi", xiaomi.recommendedNameAr)
        assertEquals("Xiaomi Phone", xiaomi.recommendedNameEn)

        val espressif = DeviceIdentifier.identify(
            mac = "00:AA:22:33:44:55",
            hostName = "",
            classId = "",
            nickname = "",
            onlineVendorName = "Espressif Inc."
        )
        assertEquals("Espressif", espressif.vendorName)
        assertEquals(DeviceType.IOT, espressif.deviceType)
        assertEquals("جهاز ذكي Espressif", espressif.recommendedNameAr)
        assertEquals("Espressif Smart IoT", espressif.recommendedNameEn)

        val dell = DeviceIdentifier.classifyVendor("Dell Inc.")!!
        assertEquals("Dell", dell.vendorName)
        assertEquals(DeviceType.LAPTOP, dell.defaultType)

        val ps = DeviceIdentifier.classifyVendor("Sony Interactive Entertainment Inc.")!!
        assertEquals("PlayStation", ps.vendorName)
        assertEquals(DeviceType.GAMING, ps.defaultType)
    }

    @Test
    fun usesNeighborHintsAndParsesActiveHostNameAndNeighbors() {
        val neighbor = NeighborEntry(
            macAddress = "00:CC:DD:EE:FF:01",
            address = "192.168.88.2",
            identity = "HAP-AC2",
            platform = "MikroTik",
            board = "RBD52G-5HacD2HnD"
        )
        val id = DeviceIdentifier.identify(
            mac = "00:CC:DD:EE:FF:01",
            hostName = "",
            classId = "",
            nickname = "",
            neighbor = neighbor
        )
        assertEquals("MikroTik HAP-AC2", id.displayName)
        assertEquals("MikroTik HAP-AC2", id.recommendedNameEn)
        assertEquals(DeviceType.IOT, id.deviceType)

        val leaseJson = """[{"address":"192.168.88.77","mac-address":"00:11:22:33:44:55","host-name":"","active-host-name":"LivingRoom-AppleTV","status":"bound"}]"""
        val leases = RouterOsRestParser.parseDhcpLeases(leaseJson)
        assertEquals("LivingRoom-AppleTV", leases.first().hostName)

        val neighborJson = """[{"mac-address":"00:cc:dd:ee:ff:01","address":"192.168.88.2","identity":"HAP-AC2","platform":"MikroTik","board":"RBD52G"}]"""
        val parsedNeighbors = RouterOsRestParser.parseNeighbors(neighborJson)
        assertEquals(1, parsedNeighbors.size)
        assertEquals("00:CC:DD:EE:FF:01", parsedNeighbors.first().macAddress)
        assertEquals("HAP-AC2", parsedNeighbors.first().identity)
    }
}
