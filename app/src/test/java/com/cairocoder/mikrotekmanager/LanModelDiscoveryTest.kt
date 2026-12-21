package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceKnowledgeStore
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.network.LanModelDiscovery
import com.cairocoder.mikrotekmanager.network.ModelOnlineLookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class LanModelDiscoveryTest {

    @Test
    fun parsesSsdpDeviceXmlCleanly() {
        val xml = """
            <?xml version="1.0"?>
            <root xmlns="urn:schemas-upnp-org:device-1-0">
              <device>
                <friendlyName>Living Room LG TV</friendlyName>
                <manufacturer>LG Electronics</manufacturer>
                <modelName>LGwebOSTV</modelName>
                <modelNumber>OLED55C3</modelNumber>
              </device>
            </root>
        """.trimIndent()

        val parsed = LanModelDiscovery.parseSsdpDeviceXml(xml, ip = "192.168.88.50")
        assertNotNull(parsed)
        assertEquals("192.168.88.50", parsed!!.ip)
        assertEquals("LG WebOS TV", parsed.exactModel)
        assertEquals("LG", parsed.vendor)
        assertEquals(DeviceType.TV, parsed.deviceType)
        assertEquals("UPnP", parsed.source)
    }

    @Test
    fun parsesMdnsTxtRecordsForAppleAndChromecast() {
        val iphone = LanModelDiscovery.parseMdnsTxtRecords(
            txtPairs = mapOf("model" to "iPhone17,2"),
            instanceName = "Said-iPhone",
            ip = "192.168.88.20"
        )
        assertNotNull(iphone)
        assertEquals("iPhone 16 Pro Max", iphone!!.exactModel)
        assertEquals("Apple", iphone.vendor)
        assertEquals(DeviceType.PHONE, iphone.deviceType)
        assertEquals("mDNS", iphone.source)

        val cast = LanModelDiscovery.parseMdnsTxtRecords(
            txtPairs = mapOf("fn" to "Living Room TV", "md" to "Chromecast"),
            ip = "192.168.88.55"
        )
        assertNotNull(cast)
        assertEquals("Chromecast (Living Room TV)", cast!!.exactModel)
        assertEquals("Google", cast.vendor)
        assertEquals(DeviceType.TV, cast.deviceType)
        assertEquals("mDNS", cast.source)
    }

    @Test
    fun parsesWikipediaOpenSearchFallback() {
        val sampleJson = """["SM-A566B",["Samsung Galaxy A56 5G"],["desc"],["https://en.wikipedia.org/wiki/Samsung_Galaxy_A56_5G"]]"""
        val match = ModelOnlineLookup.parseWikipediaOpenSearch(sampleJson, "SM-A566B")
        assertNotNull(match)
        assertEquals("Samsung Galaxy A56 5G", match!!.marketingName)
        assertEquals("Samsung", match.vendor)
        assertEquals(DeviceType.PHONE, match.deviceType)
    }

    @Test
    fun deviceKnowledgeStorePersistsExactModelAndDiscoverySourceAcrossReloads() {
        val tmpFile = File.createTempFile("device-knowledge-v190-", ".json")
        try {
            val store1 = DeviceKnowledgeStore(tmpFile)
            store1.recordDevice(
                mac = "AA:BB:CC:11:22:33",
                vendor = "Samsung",
                deviceType = DeviceType.TABLET,
                exactModel = "Samsung Galaxy Tab S9+",
                discoverySource = "mDNS"
            )

            // Reload from disk in a brand-new store instance
            val store2 = DeviceKnowledgeStore(tmpFile)
            val rec = store2.getDevice("AA:BB:CC:11:22:33")
            assertNotNull(rec)
            assertEquals("Samsung Galaxy Tab S9+", rec!!.exactModel)
            assertEquals("mDNS", rec.discoverySource)
            assertEquals(DeviceType.TABLET, rec.deviceType)
            assertEquals("Samsung", rec.vendor)
        } finally {
            tmpFile.delete()
        }
    }
}
