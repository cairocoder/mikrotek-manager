package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.vpn.VpnEngineManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnReconnectStateTest {

    @Test
    fun staleGenerationCallbacksNeverClobberNewConnectionAttempt() {
        VpnEngineManager.clearLogs()
        val (_, gen1) = VpnEngineManager.startNewSession("old.example.com:443")
        VpnEngineManager.updateState(VpnConnectionState.CONNECTING, gen1)

        // Start fresh connection attempt (gen2) while gen1 is still unwinding
        val (_, gen2) = VpnEngineManager.startNewSession("new.example.com:443")
        VpnEngineManager.updateState(VpnConnectionState.CONNECTED, gen2)

        assertFalse(VpnEngineManager.isCurrentGeneration(gen1))
        assertTrue(VpnEngineManager.isCurrentGeneration(gen2))

        // Late error / disconnect from gen1 MUST be ignored
        VpnEngineManager.updateError("Connection refused", "TRANSPORT_ERROR", gen1)
        VpnEngineManager.updateState(VpnConnectionState.DISCONNECTED, gen1)

        assertEquals(VpnConnectionState.CONNECTED, VpnEngineManager.state.value)
    }

    @Test
    fun resetStuckStateForNetworkChangeClearsErrorAndAdvancesGeneration() {
        VpnEngineManager.clearLogs()
        val (_, gen1) = VpnEngineManager.startNewSession("blocked.example.com:443")
        VpnEngineManager.updateError("Connection timed out", "CONNECTION_TIMEOUT", gen1)
        assertEquals(VpnConnectionState.ERROR, VpnEngineManager.state.value)

        VpnEngineManager.resetStuckStateForNetworkChange(context = null)
        assertEquals(VpnConnectionState.DISCONNECTED, VpnEngineManager.state.value)
        assertFalse(VpnEngineManager.isCurrentGeneration(gen1))

        // Any late callback from gen1 remains ignored
        VpnEngineManager.updateError("Late error", "TRANSPORT_ERROR", gen1)
        assertEquals(VpnConnectionState.DISCONNECTED, VpnEngineManager.state.value)
    }
}
