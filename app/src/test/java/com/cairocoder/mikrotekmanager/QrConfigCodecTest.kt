package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.util.QrCodeManager
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrConfigCodecTest {

    private val sampleSettings = RouterSettings(
        localHost = "192.168.88.1",
        wireguardHost = "10.10.20.1",
        port = 80,
        useTls = false,
        protocol = RouterProtocol.REST_V7,
        username = "app_admin",
        password = "superSecretApiPassword"
    )

    private val sampleVpn = VpnConfig(
        serverHost = "demo.sn.mynetname.net",
        serverPort = 443,
        protocol = "tcp",
        username = "vpn_user",
        password = "superSecretVpnPassword"
    )

    @Test
    fun encodesAndDecodesWithoutPasswordsByDefault() {
        val uri = QrCodeManager.encodeConfig(sampleSettings, sampleVpn, includePasswords = false)
        assertTrue(uri.startsWith("mikrotek://config?v=1&data="))

        val decoded = QrCodeManager.decodeConfig(uri)!!
        assertEquals("192.168.88.1", decoded.localHost)
        assertEquals("10.10.20.1", decoded.wireguardHost)
        assertEquals("app_admin", decoded.username)
        assertNull(decoded.password)
        assertEquals("demo.sn.mynetname.net", decoded.vpnHost)
        assertEquals(443, decoded.vpnPort)
        assertEquals("vpn_user", decoded.vpnUsername)
        assertNull(decoded.vpnPassword)
    }

    @Test
    fun encodesAndDecodesWithPasswordsWhenOptedIn() {
        val uri = QrCodeManager.encodeConfig(sampleSettings, sampleVpn, includePasswords = true)
        val decoded = QrCodeManager.decodeConfig(uri)!!
        assertEquals("superSecretApiPassword", decoded.password)
        assertEquals("superSecretVpnPassword", decoded.vpnPassword)

        val updatedSettings = QrCodeManager.applyPayloadToSettings(RouterSettings(), decoded)
        assertEquals("app_admin", updatedSettings.username)
        assertEquals("superSecretApiPassword", updatedSettings.password)
    }

    @Test
    fun rejectsInvalidQrPayloads() {
        assertTrue(runCatching { QrCodeManager.decodeConfig("https://example.com/not-mikrotek") }.isFailure)
        assertTrue(runCatching { QrCodeManager.decodeConfig("mikrotek://config?v=1&data=%%%invalid%%%") }.isFailure)
    }
}
