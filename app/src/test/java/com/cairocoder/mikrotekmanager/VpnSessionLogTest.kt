package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.diagnostics.ConnectionErrorMapper
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionSession
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.vpn.VpnSessionFormatter
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnSessionLogTest {

    @Test
    fun formatsErrorSingleSessionAndAllSessionsCleanly() {
        val err = ConnectionErrorMapper.mapVpnError("Connection refused TCP 443")
        val s1 = VpnConnectionSession(
            id = 2,
            startedAtMillis = 1700000100000L,
            serverLabel = "demo.sn.mynetname.net:443",
            status = VpnConnectionState.ERROR,
            friendlyError = err,
            lines = listOf("[18:10:05] Starting OpenVPN 3", "[18:10:08] Connection refused TCP 443")
        )
        val s2 = VpnConnectionSession(
            id = 1,
            startedAtMillis = 1700000000000L,
            serverLabel = "demo.sn.mynetname.net:443",
            status = VpnConnectionState.CONNECTED,
            lines = listOf("[18:05:00] Starting OpenVPN 3", "[18:05:02] CONNECTED 10.10.20.2")
        )

        val errCopy = VpnSessionFormatter.formatErrorForCopy(s1, AppLanguage.EN)
        assertTrue(errCopy.contains("ERR-VPN-PORT443"))
        assertTrue(errCopy.contains("Attempt #2"))

        val sessionCopy = VpnSessionFormatter.formatSessionForCopy(s1, AppLanguage.AR)
        assertTrue(sessionCopy.contains("Attempt #2"))
        assertTrue(sessionCopy.contains("Starting OpenVPN 3"))
        assertTrue(sessionCopy.contains("ERR-VPN-PORT443"))

        val allCopy = VpnSessionFormatter.formatAllSessionsForCopy(listOf(s1, s2), AppLanguage.EN)
        assertTrue(allCopy.contains("Attempt #2"))
        assertTrue(allCopy.contains("Attempt #1"))
        assertTrue(allCopy.contains("CONNECTED 10.10.20.2"))
    }
}
