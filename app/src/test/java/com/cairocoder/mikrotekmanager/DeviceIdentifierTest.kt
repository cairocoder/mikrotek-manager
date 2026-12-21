package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.model.DeviceType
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
}
