package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AdultBlockPolicy
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultBlockPolicyTest {

    private fun device(mac: String, status: DeviceStatus, safe: Boolean) = NetworkDevice(
        ip = "192.168.88." + mac.takeLast(2),
        macAddress = mac,
        hostName = "",
        nickname = "",
        status = status,
        isOnline = true,
        lastSeen = "",
        isStaticLease = false,
        leaseId = null,
        approvedListId = null,
        rejectedListId = null,
        queueId = null,
        downloadBytes = 0L,
        uploadBytes = 0L,
        downloadRateBps = 0L,
        uploadRateBps = 0L,
        maxLimit = "0/0",
        deviceType = DeviceType.PHONE,
        safeDnsEnabled = safe
    )

    @Test
    fun countsOnlyApprovedDevicesAndDetectsHomeWideState() {
        val devices = listOf(
            device("AA:00:00:00:00:10", DeviceStatus.APPROVED, true),
            device("AA:00:00:00:00:11", DeviceStatus.APPROVED, false),
            device("AA:00:00:00:00:12", DeviceStatus.PENDING, true),
            device("AA:00:00:00:00:13", DeviceStatus.BLOCKED, true)
        )
        assertEquals(2, AdultBlockPolicy.approvedCount(devices))
        assertEquals(1, AdultBlockPolicy.protectedCount(devices))
        assertFalse(AdultBlockPolicy.isHomeWideEnabled(devices))

        val allOn = devices.map { if (it.status == DeviceStatus.APPROVED) it.copy(safeDnsEnabled = true) else it }
        assertTrue(AdultBlockPolicy.isHomeWideEnabled(allOn))
        assertEquals(2, AdultBlockPolicy.protectedCount(allOn))

        assertFalse(AdultBlockPolicy.isHomeWideEnabled(emptyList()))
    }

    @Test
    fun devicesNeedingChangeSkipsAlreadyMatchingAndNonApproved() {
        val devices = listOf(
            device("AA:00:00:00:00:10", DeviceStatus.APPROVED, true),
            device("AA:00:00:00:00:11", DeviceStatus.APPROVED, false),
            device("AA:00:00:00:00:12", DeviceStatus.PENDING, false)
        )
        val toEnable = AdultBlockPolicy.devicesNeedingChange(devices, enable = true)
        assertEquals(listOf("AA:00:00:00:00:11"), toEnable.map { it.macAddress })

        val toDisable = AdultBlockPolicy.devicesNeedingChange(devices, enable = false)
        assertEquals(listOf("AA:00:00:00:00:10"), toDisable.map { it.macAddress })
    }

    @Test
    fun routerWideHomeWideFlagTurnsHomeWideOnRegardlessOfPerDeviceState() {
        val devices = listOf(
            device("AA:00:00:00:00:10", DeviceStatus.APPROVED, false),
            device("AA:00:00:00:00:11", DeviceStatus.APPROVED, false)
        )
        assertFalse(AdultBlockPolicy.isHomeWideEnabled(devices))
        assertTrue(AdultBlockPolicy.isHomeWideEnabled(devices, homeWideSafeDnsEnabled = true))
        assertTrue(AdultBlockPolicy.isHomeWideEnabled(emptyList(), homeWideSafeDnsEnabled = true))
    }

    @Test
    fun adultCategoryIdIsStableForSyncWithSafeDns() {
        assertEquals("adult_18", AdultBlockPolicy.ADULT_CATEGORY_ID)
    }
}
