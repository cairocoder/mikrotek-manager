package com.cairocoder.mikrotekmanager.vpn

/**
 * Pure decision helpers governing automatic VPN connect / reconnect behavior.
 * Guarantees that once the user explicitly turns VPN OFF ([vpnManuallyDisconnected] == true),
 * no refresh, auto-refresh tick, or network transition (Wi-Fi <-> 4G/5G) will turn VPN back ON
 * until the user explicitly taps Connect / toggles VPN ON again.
 */
object VpnAutoConnectPolicy {

    fun shouldAutoStartVpn(
        demoMode: Boolean,
        hasRouterPassword: Boolean,
        isAutoConnectionMode: Boolean,
        vpnConfigured: Boolean,
        autoConnectOnRemote: Boolean,
        vpnManuallyDisconnected: Boolean,
        currentVpnState: VpnConnectionState,
        isSilentRefresh: Boolean,
        alreadyAttemptedThisSession: Boolean
    ): Boolean {
        if (vpnManuallyDisconnected) return false
        if (demoMode || !hasRouterPassword || !isAutoConnectionMode) return false
        if (!vpnConfigured || !autoConnectOnRemote) return false
        if (currentVpnState != VpnConnectionState.DISCONNECTED && currentVpnState != VpnConnectionState.ERROR) {
            return false
        }
        if (isSilentRefresh && alreadyAttemptedThisSession) return false
        return true
    }

    fun shouldAutoReconnectOnNetworkChange(
        vpnManuallyDisconnected: Boolean,
        vpnConfigured: Boolean,
        autoConnectOnRemote: Boolean
    ): Boolean {
        if (vpnManuallyDisconnected) return false
        return vpnConfigured && autoConnectOnRemote
    }
}
