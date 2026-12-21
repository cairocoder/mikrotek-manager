package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AnalyticsAggregator
import com.cairocoder.mikrotekmanager.data.DailyDeviceUsage
import com.cairocoder.mikrotekmanager.data.DeviceCategoryStore
import com.cairocoder.mikrotekmanager.model.DeviceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class DeviceCategoryStoreTest {

    @Test
    fun seedsDefaultCategoriesAndSupportsCrudAndPersistence() {
        val dir = createTempDir("cat_store_test")
        try {
            val file = File(dir, "device_categories_v1.json")
            val store = DeviceCategoryStore(file)
            val defaults = store.getAll()
            assertEquals(5, defaults.size)
            assertNotNull(store.getById(DeviceCategoryStore.ID_FAMILY))
            assertNotNull(store.getById(DeviceCategoryStore.ID_KIDS))
            assertNotNull(store.getById(DeviceCategoryStore.ID_GUESTS))
            assertNotNull(store.getById(DeviceCategoryStore.ID_FRIENDS))
            assertNotNull(store.getById(DeviceCategoryStore.ID_SMART_HOME))

            // Cannot delete built-in category
            assertFalse(store.deleteCategory(DeviceCategoryStore.ID_KIDS))

            // Create custom category with restrictions
            val work = store.createCategory("العمل", "Work", 0xFF6366F1L)
            assertTrue(work.id.startsWith("custom_"))
            val updated = work.copy(
                blockedApps = setOf("tiktok", "roblox"),
                safeDnsAdultBlock = true,
                customBlockedDomains = setOf("https://www.reddit.com/r/all", "twitch.tv")
            )
            assertTrue(store.updateCategory(updated))
            store.assignDeviceToCategory("AA:BB:CC:11:22:33", work.id)

            // Reload from disk
            val reloaded = DeviceCategoryStore(file)
            val loadedWork = reloaded.getById(work.id)
            assertNotNull(loadedWork)
            assertEquals(setOf("tiktok", "roblox"), loadedWork!!.blockedApps)
            assertTrue(loadedWork.safeDnsAdultBlock)
            assertEquals(setOf("reddit.com", "twitch.tv"), loadedWork.customBlockedDomains)
            assertEquals(work.id, reloaded.getDeviceCategoryMap()["AA:BB:CC:11:22:33"])

            // Delete custom category cleans up assignments
            assertTrue(reloaded.deleteCategory(work.id))
            assertFalse(reloaded.getDeviceCategoryMap().containsKey("AA:BB:CC:11:22:33"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun analyticsFiltersByCategoryAndComputesCategorySummaries() {
        val dir = createTempDir("cat_analytics_test")
        try {
            val store = DeviceCategoryStore(File(dir, "cats.json"))
            store.assignDeviceToCategory("AA:00:00:00:00:01", DeviceCategoryStore.ID_KIDS)
            store.assignDeviceToCategory("AA:00:00:00:00:02", DeviceCategoryStore.ID_GUESTS)

            val today = LocalDate.of(2026, 12, 21)
            val records = listOf(
                DailyDeviceUsage(date = "2026-12-21", mac = "AA:00:00:00:00:01", ip = "192.168.88.10", deviceName = "Kids Tablet", vendorHint = "Apple", deviceType = DeviceType.PHONE, downloadBytes = 600_000L, uploadBytes = 100_000L),
                DailyDeviceUsage(date = "2026-12-21", mac = "AA:00:00:00:00:02", ip = "192.168.88.11", deviceName = "Guest Phone", vendorHint = "Samsung", deviceType = DeviceType.PHONE, downloadBytes = 250_000L, uploadBytes = 50_000L)
            )
            val catsById = store.getAll().associateBy { it.id }
            val devCats = store.getDeviceCategoryMap()

            val allReport = AnalyticsAggregator.buildReport(
                records = records,
                fromDate = today,
                toDate = today,
                categoriesById = catsById,
                deviceCategoriesByMac = devCats
            )
            assertEquals(1_000_000L, allReport.totalBytes)
            assertEquals(2, allReport.categorySummaries.size)
            assertEquals(DeviceCategoryStore.ID_KIDS, allReport.categorySummaries[0].categoryId)
            assertEquals(700_000L, allReport.categorySummaries[0].totalBytes)

            val kidsOnly = AnalyticsAggregator.buildReport(
                records = records,
                fromDate = today,
                toDate = today,
                selectedCategoryId = DeviceCategoryStore.ID_KIDS,
                categoriesById = catsById,
                deviceCategoriesByMac = devCats
            )
            assertEquals(700_000L, kidsOnly.totalBytes)
            assertEquals(1, kidsOnly.devices.size)
            assertEquals("Kids Tablet", kidsOnly.devices[0].displayName)
        } finally {
            dir.deleteRecursively()
        }
    }
}
