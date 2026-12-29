package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.RouterUsageRecord
import com.cairocoder.mikrotekmanager.data.UsageHistoryStore
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class UsageHistoryStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun makeDevice(
        ip: String,
        mac: String,
        name: String,
        down: Long,
        up: Long,
        vendor: String = "Apple",
        type: DeviceType = DeviceType.PHONE
    ): NetworkDevice = NetworkDevice(
        ip = ip,
        macAddress = mac,
        hostName = name,
        nickname = name,
        status = DeviceStatus.APPROVED,
        isOnline = true,
        lastSeen = "1m",
        isStaticLease = true,
        leaseId = "*1",
        approvedListId = "*2",
        rejectedListId = null,
        queueId = "*3",
        downloadBytes = down,
        uploadBytes = up,
        downloadRateBps = 0L,
        uploadRateBps = 0L,
        maxLimit = "0/0",
        deviceType = type,
        vendorName = vendor
    )

    @Test
    fun firstSeenRecordsBaselineOnlyAndDoesNotCountLifetimeCounterAsToday() {
        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val day1 = LocalDate.of(2026, 12, 20)
        val dev = makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Living Room TV", 500_000_000L, 40_000_000L, "Samsung", DeviceType.TV)

        store.recordSnapshot(listOf(dev), todayDate = day1, nowMillis = 1000L)

        // The queue counter is cumulative since the queue was created, so the first sighting
        // only sets the baseline and is not booked as today's usage.
        val records = store.loadRange(day1, day1)
        assertTrue(records.isEmpty())

        store.recordSnapshot(
            listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Living Room TV", 520_000_000L, 41_000_000L, "Samsung", DeviceType.TV)),
            todayDate = day1,
            nowMillis = 2000L
        )
        val after = store.loadRange(day1, day1).single()
        assertEquals(20_000_000L, after.downloadBytes)
        assertEquals(1_000_000L, after.uploadBytes)

        val baselines = store.loadBaselines()
        assertEquals(520_000_000L, baselines["AA:BB:CC:DD:EE:01"]?.lastQueueDownload)
        assertEquals(41_000_000L, baselines["AA:BB:CC:DD:EE:01"]?.lastQueueUpload)
    }

    @Test
    fun normalDeltaAccumulatesAcrossMultipleSnapshotsSameDay() {
        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val day1 = LocalDate.of(2026, 12, 20)

        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Phone A", 1000L, 200L)), todayDate = day1, nowMillis = 1000L)
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Phone A", 2500L, 500L)), todayDate = day1, nowMillis = 2000L)
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Phone A", 2500L, 500L)), todayDate = day1, nowMillis = 3000L)

        val rec = store.loadRange(day1, day1).single()
        assertEquals(1500L, rec.downloadBytes)
        assertEquals(300L, rec.uploadBytes)
    }

    @Test
    fun routerRebootOrCounterResetProducesNoNegativeDelta() {
        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val day1 = LocalDate.of(2026, 12, 20)

        // Initial 5000 / 1000
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 5000L, 1000L)), todayDate = day1, nowMillis = 1000L)
        // Router reboots -> counters reset and climb to 700 / 150
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 700L, 150L)), todayDate = day1, nowMillis = 2000L)
        // Normal increment after reboot -> 1200 / 250 (+500 / +100)
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 1200L, 250L)), todayDate = day1, nowMillis = 3000L)

        val rec = store.loadRange(day1, day1).single()
        assertEquals(700L + 500L, rec.downloadBytes)
        assertEquals(150L + 100L, rec.uploadBytes)
    }

    @Test
    fun multiDayTrackingAndRetentionPruning() {
        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val oldDay = LocalDate.of(2026, 1, 1)
        val day1 = LocalDate.of(2026, 12, 19)
        val day2 = LocalDate.of(2026, 12, 20)
        val day3 = LocalDate.of(2026, 12, 21)

        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 100L, 10L)), todayDate = oldDay)
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 400L, 50L)), todayDate = day1)
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 900L, 150L)), todayDate = day2)
        store.recordSnapshot(listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:01", "Laptop", 1100L, 200L)), todayDate = day3)

        // Old day (>180 days before day3) should be pruned
        assertTrue(store.loadRange(oldDay, oldDay).isEmpty())

        // Inclusive range day1..day2 should have 2 records
        val range = store.loadRange(day1, day2)
        assertEquals(2, range.size)
        val byDate = range.associateBy { it.date }
        assertEquals(300L, byDate["2026-12-19"]?.downloadBytes)
        assertEquals(500L, byDate["2026-12-20"]?.downloadBytes)
    }

    @Test
    fun parseRouterUsageDbAndDeduplicatedMaxMerge() {
        val rawDb = """
            # Mikrotek Manager 24/7 Usage DB
            2026-12-19|192.168.88.10/32|800000|120000
            2026-12-20|192.168.88.10|300000|90000
            2026-12-20|192.168.88.25|950000|210000
            bad-line-ignored
            2026-99-99|192.168.88.10|100|100
            2026-12-20|192.168.88.11|-50|100
        """.trimIndent()

        val parsed = UsageHistoryStore.parseRouterUsageDb(rawDb)
        assertEquals(3, parsed.size)
        assertEquals("192.168.88.10", parsed[0].ip)
        assertEquals(800000L, parsed[0].downloadBytes)

        // Router DB lines are cumulative queue counters. .10 went down from 800k to 300k (reset),
        // so 2026-12-20 usage is the counter after reset = 300k. .25 has only one snapshot, a baseline.
        val deltas = UsageHistoryStore.cumulativeSnapshotsToDailyDeltas(parsed).associateBy { it.ip + "@" + it.date }
        assertEquals(0L, deltas["192.168.88.10@2026-12-19"]!!.deltaDown)
        assertEquals(300000L, deltas["192.168.88.10@2026-12-20"]!!.deltaDown)
        assertEquals(90000L, deltas["192.168.88.10@2026-12-20"]!!.deltaUp)
        assertEquals(0L, deltas["192.168.88.25@2026-12-20"]!!.deltaDown)

        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val day20 = LocalDate.of(2026, 12, 20)
        val dev10 = makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:10", "Work Laptop", 600000L, 50000L)
        store.recordSnapshot(listOf(dev10), todayDate = day20)
        // Local ledger then sees real traffic today.
        store.recordSnapshot(
            listOf(makeDevice("192.168.88.10", "AA:BB:CC:DD:EE:10", "Work Laptop", 900000L, 100000L)),
            todayDate = day20
        )

        store.mergeRouterRecords(
            records = parsed,
            devicesByIp = mapOf("192.168.88.10" to dev10),
            todayDate = day20
        )

        val day20Records = store.loadRange(day20, day20).associateBy { it.mac }
        val d10 = day20Records["AA:BB:CC:DD:EE:10"]!!
        // Today: local delta 300k down / 50k up is kept (fresher than the hourly router snapshot).
        assertEquals(300000L, d10.downloadBytes)
        assertEquals(50000L, d10.uploadBytes)

        // Unknown IP with a single cumulative snapshot is only a baseline, not a day's usage.
        assertEquals(null, day20Records["IP:192.168.88.25"])
    }
}
