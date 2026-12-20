package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.ui.displayActiveRoute
import org.junit.Assert.assertEquals
import org.junit.Test

class VpnBadgeRouteTest {

    @Test
    fun badgeShowsVpnWhenBuiltInVpnIsConnectedEvenIfLanIpAnswers() {
        // On 5G the LAN IP 192.168.88.1 answers through the VPN split tunnel -> route reported LOCAL
        assertEquals(ActiveRoute.WIREGUARD, displayActiveRoute(ActiveRoute.LOCAL, builtInVpnConnected = true))
        assertEquals(ActiveRoute.WIREGUARD, displayActiveRoute(ActiveRoute.WIREGUARD, builtInVpnConnected = true))
    }

    @Test
    fun badgeKeepsRouteWhenVpnIsNotConnected() {
        assertEquals(ActiveRoute.LOCAL, displayActiveRoute(ActiveRoute.LOCAL, builtInVpnConnected = false))
        assertEquals(ActiveRoute.DISCONNECTED, displayActiveRoute(ActiveRoute.DISCONNECTED, builtInVpnConnected = true))
        assertEquals(ActiveRoute.DEMO, displayActiveRoute(ActiveRoute.DEMO, builtInVpnConnected = true))
    }

    @Test
    fun autoModePrefersVpnHostWhenBuiltInVpnConnected() {
        val auto = RouterSettings(connectionMode = ConnectionMode.AUTO)
        assertEquals(
            listOf(ActiveRoute.LOCAL to "192.168.88.1", ActiveRoute.WIREGUARD to "10.10.20.1"),
            MikroTikRepository.resolveCandidates(auto)
        )
        assertEquals(
            listOf(ActiveRoute.WIREGUARD to "10.10.20.1", ActiveRoute.LOCAL to "192.168.88.1"),
            MikroTikRepository.resolveCandidates(auto, preferVpn = true)
        )
        val localOnly = RouterSettings(connectionMode = ConnectionMode.LOCAL)
        assertEquals(
            listOf(ActiveRoute.LOCAL to "192.168.88.1"),
            MikroTikRepository.resolveCandidates(localOnly, preferVpn = true)
        )
    }
}
