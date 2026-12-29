package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.NetworkDevice

/** Pure helpers for the home-wide Adult & Pornography (+18) Safe DNS toggle. */
object AdultBlockPolicy {
    const val ADULT_CATEGORY_ID = "adult_18"

    fun approvedTargets(devices: List<NetworkDevice>): List<NetworkDevice> =
        devices.filter { it.status == DeviceStatus.APPROVED && it.macAddress.isNotBlank() && it.ip.isNotBlank() }

    fun protectedCount(devices: List<NetworkDevice>): Int =
        approvedTargets(devices).count { it.safeDnsEnabled }

    fun approvedCount(devices: List<NetworkDevice>): Int = approvedTargets(devices).size

    /** Home-wide is ON only when there is at least one approved device and every approved device is protected. */
    fun isHomeWideEnabled(devices: List<NetworkDevice>, homeWideSafeDnsEnabled: Boolean = false): Boolean {
        if (homeWideSafeDnsEnabled) return true
        val targets = approvedTargets(devices)
        return targets.isNotEmpty() && targets.all { it.safeDnsEnabled }
    }

    /** Devices that still need a change to reach the requested home-wide state. */
    fun devicesNeedingChange(devices: List<NetworkDevice>, enable: Boolean): List<NetworkDevice> =
        approvedTargets(devices).filter { it.safeDnsEnabled != enable }
}
