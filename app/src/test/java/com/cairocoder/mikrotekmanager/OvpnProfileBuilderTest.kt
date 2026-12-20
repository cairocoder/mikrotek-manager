package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.vpn.OvpnProfileBuilder
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.vpn.VpnSetupMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OvpnProfileBuilderTest {

    @Test
    fun parseMikroTikTcp443ProfileWithInlineCerts() {
        val sample = """
            client
            dev tun
            proto tcp-client
            remote example.sn.mynetname.net 443
            resolv-retry infinite
            nobind
            persist-key
            persist-tun
            remote-cert-tls server
            cipher AES-256-GCM
            data-ciphers AES-256-GCM:AES-256-CBC
            data-ciphers-fallback AES-256-CBC
            auth SHA256
            auth-user-pass
            route-nopull
            route 192.168.88.0 255.255.255.0
            route 10.10.20.0 255.255.255.0
            verb 3
            <ca>
            -----BEGIN CERTIFICATE-----
            MIIDTESTCA
            -----END CERTIFICATE-----
            </ca>
            <cert>
            -----BEGIN CERTIFICATE-----
            MIIDTESTCERT
            -----END CERTIFICATE-----
            </cert>
            <key>
            -----BEGIN PRIVATE KEY-----
            MIIEVTESTKEY
            -----END PRIVATE KEY-----
            </key>
        """.trimIndent()

        assertNull(OvpnProfileBuilder.validateProfile(sample))
        val summary = OvpnProfileBuilder.parseProfile(sample)
        assertEquals("example.sn.mynetname.net", summary.remoteHost)
        assertEquals(443, summary.remotePort)
        assertEquals("tcp", summary.protocol)
        assertTrue(summary.hasInlineCa)
        assertTrue(summary.hasInlineCert)
        assertTrue(summary.hasInlineKey)
        assertTrue(summary.requiresUserPass)
        assertEquals(2, summary.routes.size)
    }

    @Test
    fun buildClientProfileForAutoSetupAndManualModes() {
        val caPem = "-----BEGIN CERTIFICATE-----\nTESTCA\n-----END CERTIFICATE-----"
        val profile = OvpnProfileBuilder.buildClientProfile(
            host = "demo.sn.mynetname.net",
            port = 443,
            protocol = "tcp",
            lanSubnet = "192.168.88.0",
            vpnSubnet = "10.10.20.0",
            caPem = caPem
        )

        assertNull(OvpnProfileBuilder.validateProfile(profile))
        assertTrue(profile.contains("proto tcp-client"))
        assertTrue(profile.contains("remote demo.sn.mynetname.net 443"))
        assertTrue(profile.contains("cipher AES-256-GCM"))
        assertTrue(profile.contains("data-ciphers AES-256-GCM:AES-256-CBC"))
        assertTrue(profile.contains("auth SHA256"))
        assertTrue(profile.contains("auth-user-pass"))
        assertTrue(profile.contains("route-nopull"))
        assertTrue(profile.contains("route 192.168.88.0 255.255.255.0"))
        assertTrue(profile.contains("route 10.10.20.0 255.255.255.0"))
        assertTrue(profile.contains("remote-cert-tls server"))
        assertTrue(profile.contains("<ca>"))

        val parsed = OvpnProfileBuilder.parseProfile(profile)
        assertEquals("demo.sn.mynetname.net", parsed.remoteHost)
        assertEquals(443, parsed.remotePort)
        assertEquals("tcp", parsed.protocol)
        assertTrue(parsed.hasInlineCa)
        assertFalse(parsed.hasInlineCert)
    }

    @Test
    fun buildClientProfileUdpWithoutCa() {
        val profile = OvpnProfileBuilder.buildClientProfile(
            host = "vpn.example.com",
            port = 1194,
            protocol = "udp",
            caPem = null
        )
        assertNull(OvpnProfileBuilder.validateProfile(profile))
        val parsed = OvpnProfileBuilder.parseProfile(profile)
        assertEquals("vpn.example.com", parsed.remoteHost)
        assertEquals(1194, parsed.remotePort)
        assertEquals("udp", parsed.protocol)
        assertFalse(parsed.hasInlineCa)
        assertFalse(profile.contains("remote-cert-tls server"))
    }

    @Test
    fun validateRejectsEmptyOrMissingRemote() {
        assertNotNull(OvpnProfileBuilder.validateProfile(""))
        assertNotNull(OvpnProfileBuilder.validateProfile("client\ndev tun\nproto tcp-client"))
    }

    @Test
    fun deriveLanNetworkAndGenerateStrongPassword() {
        assertEquals("192.168.88.0", OvpnProfileBuilder.deriveLanNetwork("192.168.88.1"))
        assertEquals("10.0.5.0", OvpnProfileBuilder.deriveLanNetwork("10.0.5.254"))
        assertEquals("192.168.88.0", OvpnProfileBuilder.deriveLanNetwork("invalid"))

        val p1 = OvpnProfileBuilder.generateStrongPassword(24)
        val p2 = OvpnProfileBuilder.generateStrongPassword(24)
        assertEquals(24, p1.length)
        assertEquals(24, p2.length)
        assertNotEquals(p1, p2)
    }

    @Test
    fun vpnConfigModesAndStates() {
        val empty = VpnConfig()
        assertFalse(empty.isConfigured)

        val manual = VpnConfig(
            setupMode = VpnSetupMode.MANUAL,
            serverHost = "home.example.net",
            serverPort = 443,
            protocol = "tcp",
            username = "mikrotek_app_vpn",
            password = "StrongTestPassword123"
        )
        assertTrue(manual.isConfigured)
        assertTrue(manual.effectiveProfileContent("192.168.88.1").contains("remote home.example.net 443"))

        assertEquals(4, VpnConnectionState.entries.size)
        assertEquals("VPN متصل", VpnConnectionState.CONNECTED.labelAr)
        assertEquals("جاري الاتصال...", VpnConnectionState.CONNECTING.labelAr)
    }
}
