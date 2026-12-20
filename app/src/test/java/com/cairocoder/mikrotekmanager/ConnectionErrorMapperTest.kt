package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.diagnostics.ConnectionErrorMapper
import com.cairocoder.mikrotekmanager.util.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionErrorMapperTest {

    @Test
    fun mapsAllVpnErrorCodesWithFailedStepAndBilingualTips() {
        val cases = listOf(
            Triple("VPN permission denied by user", "ERR-VPN-PERM", 0),
            Triple("Missing .ovpn profile content", "ERR-VPN-CONFIG", 0),
            Triple("Unable to resolve host example.mynetname.net", "ERR-VPN-DNS", 1),
            Triple("Connection refused on port 443", "ERR-VPN-PORT443", 1),
            Triple("CERT_VERIFY_FAIL: TLS handshake failed", "ERR-VPN-CERT", 2),
            Triple("AUTH_FAILED: invalid credentials", "ERR-VPN-AUTH", 2),
            Triple("TUN_ERROR: failed to configure route", "ERR-VPN-TUN", 3)
        )

        cases.forEach { (raw, expectedCode, expectedStep) ->
            val err = ConnectionErrorMapper.mapVpnError(raw)
            assertEquals("Code mismatch for $raw", expectedCode, err.code)
            assertEquals("Step mismatch for $raw", expectedStep, err.failedStepIndex)
            assertTrue(err.title(AppLanguage.AR).isNotBlank())
            assertTrue(err.title(AppLanguage.EN).isNotBlank())
            assertTrue(err.tip(AppLanguage.AR).isNotBlank())
            assertTrue(err.tip(AppLanguage.EN).isNotBlank())
            val copied = err.formatForCopy(AppLanguage.EN)
            assertTrue(copied.contains(expectedCode))
            assertTrue(copied.contains("Tip:"))
        }
    }

    @Test
    fun mapsAllApiErrorCodesWithFailedStepAndBilingualTips() {
        val cases = listOf(
            Triple(RuntimeException("HTTP 401 Unauthorized"), "ERR-API-AUTH", 2),
            Triple(RuntimeException("HTTP 404 Not Found /rest"), "ERR-API-REST-OFF", 2),
            Triple(java.net.SocketTimeoutException("connect timed out"), "ERR-API-TIMEOUT", 1),
            Triple(java.net.ConnectException("unreachable network"), "ERR-API-UNREACHABLE", 0)
        )

        cases.forEach { (throwable, expectedCode, expectedStep) ->
            val err = ConnectionErrorMapper.mapApiError(throwable)
            assertEquals("Code mismatch for ${throwable.message}", expectedCode, err.code)
            assertEquals("Step mismatch for ${throwable.message}", expectedStep, err.failedStepIndex)
            assertTrue(err.message(AppLanguage.AR).isNotBlank())
            assertTrue(err.message(AppLanguage.EN).isNotBlank())
        }
    }
}
