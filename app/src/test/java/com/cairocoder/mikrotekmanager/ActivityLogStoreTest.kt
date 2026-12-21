package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.ActivityEventType
import com.cairocoder.mikrotekmanager.data.ActivityLogStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ActivityLogStoreTest {

    @Test
    fun logsNewestFirstCapsAtMaxEntriesAndPersists() {
        val dir = createTempDir("activity_log_test")
        try {
            val file = File(dir, "activity_log_v1.json")
            val store = ActivityLogStore(file, maxEntries = 5)
            for (i in 1..7) {
                store.log(
                    type = ActivityEventType.DEVICE_APPROVED,
                    detailAr = "حدث $i",
                    detailEn = "Event $i",
                    deviceName = "Device $i",
                    macAddress = "AA:BB:CC:DD:EE:0$i",
                    timestampMillis = 1000L * i
                )
            }
            val list = store.getAll()
            assertEquals(5, list.size)
            assertEquals("Event 7", list.first().detailEn)
            assertEquals("Event 3", list.last().detailEn)

            val reloaded = ActivityLogStore(file, maxEntries = 5)
            assertEquals(5, reloaded.getAll().size)
            assertEquals("Device 7", reloaded.getAll().first().deviceName)

            reloaded.clear()
            assertTrue(reloaded.getAll().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
