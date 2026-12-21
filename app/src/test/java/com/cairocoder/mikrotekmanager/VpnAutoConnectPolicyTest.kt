package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.vpn.VpnAutoConnectPolicy
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnAutoConnectPolicyTest {

    @Test
    fun manualDisconnectBlocksAutoStartOnSilentAndManualRefresh() {
        // Silent background refresh
        assertFalse(
            VpnAutoConnectPolicy.shouldAutoStartVpn(
                demoMode = false,
                hasRouterPassword = true,
                isAutoConnectionMode = true,
                vpnConfigured = true,
                autoConnectOnRemote = true,
                vpnManuallyDisconnected = true,
                currentVpnState = VpnConnectionState.DISCONNECTED,
                isSilentRefresh = true,
                alreadyAttemptedThisSession = false
            )
        )
        // Explicit pull-to-refresh or network transition refresh
        assertFalse(
            VpnAutoConnectPolicy.shouldAutoStartVpn(
                demoMode = false,
                hasRouterPassword = true,
                isAutoConnectionMode = true,
                vpnConfigured = true,
                autoConnectOnRemote = true,
                vpnManuallyDisconnected = true,
                currentVpnState = VpnConnectionState.DISCONNECTED,
                isSilentRefresh = false,
                alreadyAttemptedThisSession = false
            )
        )
        // Even if VPN previously errored
        assertFalse(
            VpnAutoConnectPolicy.shouldAutoStartVpn(
                demoMode = false,
                hasRouterPassword = true,
                isAutoConnectionMode = true,
                vpnConfigured = true,
                autoConnectOnRemote = true,
                vpnManuallyDisconnected = true,
                currentVpnState = VpnConnectionState.ERROR,
                isSilentRefresh = false,
                alreadyAttemptedThisSession = false
            )
        )
    }

    @Test
    fun manualDisconnectBlocksNetworkChangeAutoReconnect() {
        assertFalse(
            VpnAutoConnectPolicy.shouldAutoReconnectOnNetworkChange(
                vpnManuallyDisconnected = true,
                vpnConfigured = true,
                autoConnectOnRemote = true
            )
        )
    }

    @Test
    fun explicitUserConnectReEnablesAutoConnectAndNetworkReconnect() {
        assertTrue(
            VpnAutoConnectPolicy.shouldAutoStartVpn(
                demoMode = false,
                hasRouterPassword = true,
                isAutoConnectionMode = true,
                vpnConfigured = true,
                autoConnectOnRemote = true,
                vpnManuallyDisconnected = false,
                currentVpnState = VpnConnectionState.DISCONNECTED,
                isSilentRefresh = true,
                alreadyAttemptedThisSession = false
            )
        )
        assertTrue(
            VpnAutoConnectPolicy.shouldAutoReconnectOnNetworkChange(
                vpnManuallyDisconnected = false,
                vpnConfigured = true,
                autoConnectOnRemote = true
            )
        )
    }

    @Test
    fun silentRefreshRespectsAlreadyAttemptedSessionFlag() {
        assertFalse(
            VpnAutoConnectPolicy.shouldAutoStartVpn(
                demoMode = false,
                hasRouterPassword = true,
                isAutoConnectionMode = true,
                vpnConfigured = true,
                autoConnectOnRemote = true,
                vpnManuallyDisconnected = false,
                currentVpnState = VpnConnectionState.DISCONNECTED,
                isSilentRefresh = true,
                alreadyAttemptedThisSession = true
            )
        )
    }
}
