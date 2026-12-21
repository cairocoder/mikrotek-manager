package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceModelCatalog
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.util.DeviceIdentifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceModelCatalogTest {

    @Test
    fun decodesSamsungPhoneAndTabletCodes() {
        val a56 = DeviceModelCatalog.decodeAny("SM-A566B")
        assertNotNull(a56)
        assertEquals("Samsung Galaxy A56 5G", a56!!.marketingName)
        assertEquals("Samsung", a56.vendor)
        assertEquals(DeviceType.PHONE, a56.deviceType)
        assertTrue(a56.isExactModel)

        val tabS9Plus = DeviceModelCatalog.decodeAny("SM-X810")
        assertNotNull(tabS9Plus)
        assertEquals("Samsung Galaxy Tab S9+", tabS9Plus!!.marketingName)
        assertEquals(DeviceType.TABLET, tabS9Plus.deviceType)
        assertTrue(tabS9Plus.isExactModel)

        val tabA9Plus = DeviceModelCatalog.decodeAny("SM-X210")
        assertNotNull(tabA9Plus)
        assertEquals("Samsung Galaxy Tab A9+", tabA9Plus!!.marketingName)
        assertEquals(DeviceType.TABLET, tabA9Plus.deviceType)

        val s24Ultra = DeviceModelCatalog.decodeAny("SM-S928B/DS")
        assertNotNull(s24Ultra)
        assertEquals("Samsung Galaxy S24 Ultra", s24Ultra!!.marketingName)
        assertEquals(DeviceType.PHONE, s24Ultra.deviceType)

        // Unknown future SM-X* falls back to TABLET
        val futureTab = DeviceModelCatalog.decodeAny("SM-X999B")
        assertNotNull(futureTab)
        assertEquals(DeviceType.TABLET, futureTab!!.deviceType)
    }

    @Test
    fun decodesAppleHardwareIdentifiers() {
        val proMax = DeviceModelCatalog.decodeAny("iPhone17,2")
        assertNotNull(proMax)
        assertEquals("iPhone 16 Pro Max", proMax!!.marketingName)
        assertEquals("Apple", proMax.vendor)
        assertEquals(DeviceType.PHONE, proMax.deviceType)
        assertTrue(proMax.isExactModel)

        val pro = DeviceModelCatalog.decodeAny("iPhone17,1")
        assertNotNull(pro)
        assertEquals("iPhone 16 Pro", pro!!.marketingName)
        assertEquals(DeviceType.PHONE, pro.deviceType)

        val ipadPro = DeviceModelCatalog.decodeAny("iPad16,3")
        assertNotNull(ipadPro)
        assertTrue(ipadPro!!.marketingName.startsWith("iPad Pro"))
        assertEquals(DeviceType.TABLET, ipadPro.deviceType)
        assertTrue(ipadPro.isExactModel)
    }

    @Test
    fun cleansFriendlyHostnamesAndIgnoresNoise() {
        val galaxyHost = DeviceModelCatalog.decodeAny("Galaxy-A56-5G.local")
        assertNotNull(galaxyHost)
        assertEquals("Samsung Galaxy A56 5G", galaxyHost!!.marketingName)
        assertEquals(DeviceType.PHONE, galaxyHost.deviceType)

        val redmiHost = DeviceModelCatalog.decodeAny("Redmi-Note-13-Pro")
        assertNotNull(redmiHost)
        assertEquals("Redmi Note 13 Pro", redmiHost!!.marketingName)
        assertEquals("Xiaomi", redmiHost.vendor)
        assertEquals(DeviceType.PHONE, redmiHost.deviceType)

        val lgTv = DeviceModelCatalog.decodeAny("LGwebOSTV")
        assertNotNull(lgTv)
        assertEquals("LG WebOS TV", lgTv!!.marketingName)
        assertEquals("LG", lgTv.vendor)
        assertEquals(DeviceType.TV, lgTv.deviceType)

        assertNull(DeviceModelCatalog.decodeAny("android-a1b2c3d4e5f6"))
        assertNull(DeviceModelCatalog.decodeAny("AA:BB:CC:DD:EE:FF"))
    }

    @Test
    fun deviceIdentifierUsesModelCatalogAndKnownExactModel() {
        val fromHost = DeviceIdentifier.identify(
            mac = "CC:B1:1A:11:22:33",
            hostName = "SM-X810",
            classId = "android-dhcp-14",
            nickname = ""
        )
        assertEquals("Samsung Galaxy Tab S9+", fromHost.exactModel)
        assertEquals("DHCP Model", fromHost.discoverySource)
        assertEquals(DeviceType.TABLET, fromHost.deviceType)
        assertEquals("Samsung Galaxy Tab S9+", fromHost.displayName)

        val fromKnown = DeviceIdentifier.identify(
            mac = "02:AA:BB:CC:DD:EE",
            hostName = "",
            classId = null,
            nickname = "",
            knownExactModel = "iPhone 16 Pro Max",
            knownDiscoverySource = "mDNS"
        )
        assertEquals("iPhone 16 Pro Max", fromKnown.exactModel)
        assertEquals("mDNS", fromKnown.discoverySource)
        assertEquals("iPhone 16 Pro Max", fromKnown.displayName)
    }
}
