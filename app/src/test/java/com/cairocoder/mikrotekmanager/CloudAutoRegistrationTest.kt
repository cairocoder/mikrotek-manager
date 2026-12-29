package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.CloudAutoRegistrationPolicy
import com.cairocoder.mikrotekmanager.data.CloudRouterIdentity
import com.cairocoder.mikrotekmanager.model.RouterHardwareIdentity
import com.cairocoder.mikrotekmanager.network.CloudHttpException
import com.cairocoder.mikrotekmanager.network.DeepAnalyticsClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CloudAutoRegistrationTest {

    @Test
    fun parseRegistration_readsIssuedTokenAndCollector() {
        val json = """
            {"ok":true,"routerId":"abc123","token":"0123456789abcdef","routerWanIp":"197.45.10.22",
             "collectorHost":"91.229.245.170","collectorPort":2055}
        """.trimIndent()
        val r = DeepAnalyticsClient.parseRegistration(json)
        assertTrue(r.ok)
        assertEquals("abc123", r.routerId)
        assertEquals("0123456789abcdef", r.token)
        assertEquals("197.45.10.22", r.routerWanIp)
        assertEquals("91.229.245.170", r.collectorHost)
        assertEquals(2055, r.collectorPort)
    }

    @Test
    fun parseRegistration_defaultsCollectorWhenMissing() {
        val r = DeepAnalyticsClient.parseRegistration("""{"ok":true,"routerId":"abc123","token":"t"}""")
        assertEquals("91.229.245.170", r.collectorHost)
        assertEquals(2055, r.collectorPort)
    }

    @Test(expected = IOException::class)
    fun parseRegistration_rejectsMissingToken() {
        DeepAnalyticsClient.parseRegistration("""{"ok":true,"routerId":"abc123"}""")
    }

    @Test
    fun buildRegisterPayload_containsRouterFields() {
        val o = JSONObject(DeepAnalyticsClient.buildRegisterPayload(" rid ", "Home hEX", "197.45.10.22"))
        assertEquals("rid", o.getString("routerId"))
        assertEquals("Home hEX", o.getString("routerName"))
        assertEquals("197.45.10.22", o.getString("routerWanIp"))
    }

    @Test
    fun routerId_isStableSha256HexAndPrefersSerial() {
        val a = CloudRouterIdentity.deriveRouterId(
            RouterHardwareIdentity(serialNumber = "HXX0ABC123", macAddress = "48:8F:5A:11:22:33", identity = "MikroTik"), "192.168.88.1")
        val b = CloudRouterIdentity.deriveRouterId(
            RouterHardwareIdentity(serialNumber = "hxx0abc123", macAddress = "AA:BB:CC:DD:EE:FF", identity = "Renamed"), "10.10.20.1")
        assertEquals(a, b) // same serial -> same id regardless of host/route/name
        assertEquals(64, a.length)
        assertTrue(a.matches(Regex("^[a-f0-9]{64}$")))
    }

    @Test
    fun routerId_fallsBackToMacThenIdentityHost() {
        val mac1 = CloudRouterIdentity.deriveRouterId(RouterHardwareIdentity(macAddress = "48:8f:5a:11:22:33"), "192.168.88.1")
        val mac2 = CloudRouterIdentity.deriveRouterId(RouterHardwareIdentity(macAddress = "48-8F-5A-11-22-33"), "10.0.0.1")
        assertEquals(mac1, mac2)
        val host1 = CloudRouterIdentity.deriveRouterId(RouterHardwareIdentity(identity = "Home"), "192.168.88.1", "192.168.88.1")
        val host2 = CloudRouterIdentity.deriveRouterId(RouterHardwareIdentity(identity = "Home"), "10.10.20.1", "192.168.88.1")
        assertEquals(host1, host2) // local host keeps id stable across LAN/VPN routes
        assertNotEquals(mac1, host1)
        val other = CloudRouterIdentity.deriveRouterId(RouterHardwareIdentity(serialNumber = "OTHER"), "192.168.88.1")
        assertNotEquals(mac1, other)
    }

    @Test
    fun publicIpv4Filter_rejectsPrivateAndKeepsPublic() {
        assertEquals("197.45.10.22", CloudRouterIdentity.publicIpv4OrEmpty("197.45.10.22"))
        listOf("192.168.88.1", "10.10.20.1", "172.16.0.1", "100.64.1.1", "127.0.0.1", "", "abc", "1.2.3.999").forEach {
            assertEquals("", CloudRouterIdentity.publicIpv4OrEmpty(it))
        }
    }

    @Test
    fun autoRegistration_whenTokenBlank() {
        assertTrue(CloudAutoRegistrationPolicy.shouldRegister("", null))
        assertTrue(CloudAutoRegistrationPolicy.shouldRegister(null, null))
        assertTrue(CloudAutoRegistrationPolicy.shouldRegister("   ", null))
    }

    @Test
    fun autoRegistration_notNeededWhenTokenPresentAndNoError() {
        assertFalse(CloudAutoRegistrationPolicy.shouldRegister("per-router-token", null))
        assertFalse(CloudAutoRegistrationPolicy.shouldRegister("per-router-token", IOException("timeout")))
    }

    @Test
    fun autoRegistration_reregistersOn401() {
        assertTrue(CloudAutoRegistrationPolicy.shouldRegister("stale", CloudHttpException(401, "Cloud Analytics HTTP 401: Unauthorized")))
        assertTrue(CloudAutoRegistrationPolicy.shouldRegister("stale", RuntimeException(CloudHttpException(401, "x"))))
        assertTrue(DeepAnalyticsClient.isUnauthorized(IOException("Cloud Analytics HTTP 401: Unauthorized")))
        assertFalse(DeepAnalyticsClient.isUnauthorized(CloudHttpException(429, "rate")))
        assertFalse(CloudAutoRegistrationPolicy.shouldRegister("ok", CloudHttpException(500, "server")))
    }

    @Test
    fun dnsMapPayload_includesRouterWanIpWhenKnown() {
        val withWan = JSONObject(DeepAnalyticsClient.buildDnsMapPayload(emptyList(), emptyList(), "197.45.10.22"))
        assertEquals("197.45.10.22", withWan.getString("routerWanIp"))
        val without = JSONObject(DeepAnalyticsClient.buildDnsMapPayload(emptyList(), emptyList()))
        assertFalse(without.has("routerWanIp"))
    }
}
