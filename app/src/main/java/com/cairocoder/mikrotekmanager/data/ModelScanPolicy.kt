package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import java.util.Locale

/**
 * Pure decision logic for when automatic LAN model discovery should run.
 * A brand-new pending request (MAC not scanned yet) always bypasses the periodic throttle.
 */
object ModelScanPolicy {
    const val PERIODIC_INTERVAL_MS: Long = 5 * 60 * 1000L

    fun canProbeLan(route: ActiveRoute): Boolean =
        route == ActiveRoute.LOCAL || route == ActiveRoute.WIREGUARD

    fun newPendingMacs(devices: List<NetworkDevice>, scannedPendingMacs: Set<String>): Set<String> =
        devices
            .filter { it.status == DeviceStatus.PENDING && it.macAddress.isNotBlank() }
            .map { it.macAddress.trim().uppercase(Locale.US) }
            .filter { it !in scannedPendingMacs }
            .toSet()

    fun shouldRunAutomaticLanScan(
        route: ActiveRoute,
        nowMillis: Long,
        lastScanMillis: Long,
        hasNewPending: Boolean,
        intervalMs: Long = PERIODIC_INTERVAL_MS
    ): Boolean {
        if (!canProbeLan(route)) return false
        if (hasNewPending) return true
        return nowMillis - lastScanMillis > intervalMs
    }

    /** Pending devices first, so a capped probe list never starves new requests. */
    fun prioritizeProbeIps(devices: List<NetworkDevice>): List<String> =
        devices
            .filter { it.ip.isNotBlank() && (it.nickname.isBlank() || it.exactModel.isBlank()) }
            .sortedBy { if (it.status == DeviceStatus.PENDING) 0 else 1 }
            .map { it.ip }
            .distinct()
}
