package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.DeviceKnowledgeStore
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class DeviceKnowledgeStoreTest {

    @Test
    fun persistsDevicesAndVendorsAcrossReloads() {
        val dir = createTempDir("knowledge_test")
        try {
            val file = File(dir, "device_knowledge_v1.json")
            val store1 = DeviceKnowledgeStore(file)
            store1.recordDevice(
                mac = "CC:B1:1A:00:11:22",
                name = "Living Room TV",
                vendor = "Samsung",
                deviceType = DeviceType.TV,
                osHint = "Tizen",
                categoryId = "family",
                updateCategory = true,
                nowEpoch = 1_700_000_000_000L
            )
            store1.recordVendor("D8:3A:DD", "Raspberry Pi", DeviceType.IOT, source = "online")

            val store2 = DeviceKnowledgeStore(file)
            val rec = store2.getDevice("CC:B1:1A:00:11:22")
            assertNotNull(rec)
            assertEquals("Living Room TV", rec!!.name)
            assertEquals("Samsung", rec.vendor)
            assertEquals(DeviceType.TV, rec.deviceType)
            assertEquals("family", rec.categoryId)

            val vSamsung = store2.getVendor("CCB11A")
            assertNotNull(vSamsung)
            assertEquals("Samsung", vSamsung!!.vendor)

            val vPi = store2.getVendor("D8:3A:DD:11:22:33")
            assertNotNull(vPi)
            assertEquals("Raspberry Pi", vPi!!.vendor)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun learnFromDevicesSkipsRandomizedMacVendorButSavesRealVendors() {
        val dir = createTempDir("knowledge_learn_test")
        try {
            val file = File(dir, "device_knowledge_v1.json")
            val store = DeviceKnowledgeStore(file)
            val realDev = NetworkDevice(
                ip = "192.168.88.20",
                macAddress = "AC:BC:32:11:22:33",
                hostName = "MacBook-Pro",
                nickname = "",
                status = DeviceStatus.APPROVED,
                isOnline = true,
                lastSeen = "1s",
                isStaticLease = true,
                leaseId = "*1",
                approvedListId = "*2",
                rejectedListId = null,
                queueId = "*3",
                downloadBytes = 0,
                uploadBytes = 0,
                downloadRateBps = 0,
                uploadRateBps = 0,
                maxLimit = "0/0",
                deviceType = DeviceType.LAPTOP,
                vendorName = "Apple",
                isRandomizedMac = false,
                resolvedName = "MacBook-Pro"
            )
            val privDev = realDev.copy(
                ip = "192.168.88.21",
                macAddress = "DA:11:22:33:44:55",
                hostName = "",
                vendorName = "Private Wi-Fi",
                isRandomizedMac = true,
                resolvedName = "Private Wi-Fi Mobile"
            )
            store.learnFromDevices(listOf(realDev, privDev))
            assertEquals("Apple", store.getVendor("ACBC32")?.vendor)
            assertNull(store.getVendor("DA1122"))
            assertEquals(DeviceType.LAPTOP, store.getDevice("AC:BC:32:11:22:33")?.deviceType)
        } finally {
            dir.deleteRecursively()
        }
    }
}
