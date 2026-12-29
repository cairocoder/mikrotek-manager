package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AnalyticsAggregator
import com.cairocoder.mikrotekmanager.data.DeepUsageReconciler
import com.cairocoder.mikrotekmanager.data.RouterUsageRecord
import com.cairocoder.mikrotekmanager.data.UsageHistoryStore
import com.cairocoder.mikrotekmanager.model.DeviceCategoryBreakdown
import com.cairocoder.mikrotekmanager.model.DeviceCategoryUsage
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class UsageReconciliationV205Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val mb = 1024L * 1024L

    private fun dev(down: Long, up: Long) = NetworkDevice(
        ip = "192.168.88.50",
        macAddress = "AA:BB:CC:DD:EE:50",
        hostName = "Phone",
        nickname = "Phone",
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
        deviceType = DeviceType.PHONE,
        vendorName = "Apple"
    )

    private fun cat(name: String, down: Long, up: Long) = DeviceCategoryUsage(
        category = name,
        bytesDown = down,
        bytesUp = up,
        totalBytes = down + up,
        durationSec = 60L,
        appCount = 1,
        sessionCount = 1
    )

    private fun breakdown(cats: List<DeviceCategoryUsage>): DeviceCategoryBreakdown {
        val d = cats.sumOf { it.bytesDown }
        val u = cats.sumOf { it.bytesUp }
        return DeviceCategoryBreakdown(
            device = "AA:BB:CC:DD:EE:50",
            fromEpoch = 0L,
            toEpoch = 1L,
            totalBytesDown = d,
            totalBytesUp = u,
            totalBytes = d + u,
            totalDurationSec = 0L,
            totalSessions = cats.size,
            hourly = emptyList(),
            categories = cats
        )
    }

    /**
     * Router DB holds cumulative queue counters at the end of each day.
     * Before the fix, max-merging them and summing 7 days produced about 7x the running total.
     */
    @Test
    fun sevenDayRangeSumsDailyDeltasNotCumulativeCounters() {
        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val from = LocalDate.of(2026, 12, 23)
        val to = LocalDate.of(2026, 12, 29)
        // Lifetime counter before the range: ~9 GB. Daily usage during the range: ~100 MB/day.
        val base = 9_000L * mb
        val records = mutableListOf<RouterUsageRecord>()
        records.add(RouterUsageRecord("2026-12-22", "192.168.88.50", base, 1_000L * mb))
        var cumDown = base
        var cumUp = 1_000L * mb
        val dailyDown = listOf(80L, 120L, 90L, 110L, 70L, 130L, 85L).map { it * mb }
        val dailyUp = listOf(20L, 25L, 15L, 30L, 10L, 35L, 9L).map { it * mb }
        for (i in 0 until 7) {
            cumDown += dailyDown[i]
            cumUp += dailyUp[i]
            records.add(RouterUsageRecord(from.plusDays(i.toLong()).toString(), "192.168.88.50", cumDown, cumUp))
        }

        // Simulate the old polluted ledger: older app versions stored the cumulative snapshot per day.
        val polluted = File(tempFolder.root, "usage.json")
        val daysJson = StringBuilder()
        for (r in records.filter { it.date >= "2026-12-23" }) {
            if (daysJson.isNotEmpty()) daysJson.append(",")
            daysJson.append("\"").append(r.date).append("\":{\"AA:BB:CC:DD:EE:50\":{\"down\":")
                .append(r.downloadBytes).append(",\"up\":").append(r.uploadBytes)
                .append(",\"name\":\"Phone\",\"ip\":\"192.168.88.50\",\"vendor\":\"Apple\",\"type\":\"PHONE\"}}")
        }
        polluted.writeText("{\"version\":1,\"baselines\":{},\"days\":{$daysJson}}")

        val before = AnalyticsAggregator.buildReport(store.loadRange(from, to), from, to).devices.single()
        assertTrue("polluted ledger should be inflated", before.totalBytes > 60_000L * mb)

        store.mergeRouterRecords(records, mapOf("192.168.88.50" to dev(cumDown, cumUp)), todayDate = to)

        val after = AnalyticsAggregator.buildReport(store.loadRange(from, to), from, to).devices.single()
        assertEquals(dailyDown.sum(), after.downloadBytes)
        assertEquals(dailyUp.sum(), after.uploadBytes)
        assertEquals(7, after.dailyBreakdown.size)
        after.dailyBreakdown.sortedBy { it.date }.forEachIndexed { i, p ->
            assertEquals(dailyDown[i], p.downloadBytes)
            assertEquals(dailyUp[i], p.uploadBytes)
        }
    }

    @Test
    fun counterResetBetweenDaysCountsUsageSinceReset() {
        val records = listOf(
            RouterUsageRecord("2026-12-27", "10.0.0.2", 5_000L * mb, 500L * mb),
            RouterUsageRecord("2026-12-28", "10.0.0.2", 5_200L * mb, 520L * mb),
            // reboot / reset
            RouterUsageRecord("2026-12-29", "10.0.0.2", 150L * mb, 15L * mb)
        )
        val d = UsageHistoryStore.cumulativeSnapshotsToDailyDeltas(records).associateBy { it.date }
        assertEquals(200L * mb, d["2026-12-28"]!!.deltaDown)
        assertEquals(150L * mb, d["2026-12-29"]!!.deltaDown)
        assertEquals(15L * mb, d["2026-12-29"]!!.deltaUp)
    }

    @Test
    fun genuineLocalDeltaIsNotTreatedAsCumulative() {
        val store = UsageHistoryStore(File(tempFolder.root, "usage.json"))
        val day = LocalDate.of(2026, 12, 28)
        val past = LocalDate.of(2026, 12, 29)
        store.recordSnapshot(listOf(dev(1_000L * mb, 100L * mb)), todayDate = day)
        store.recordSnapshot(listOf(dev(1_300L * mb, 140L * mb)), todayDate = day)
        // Router sampled earlier: cumulative 1,250 MB, previous day 1,000 MB -> delta 250 MB.
        val records = listOf(
            RouterUsageRecord("2026-12-27", "192.168.88.50", 1_000L * mb, 100L * mb),
            RouterUsageRecord("2026-12-28", "192.168.88.50", 1_250L * mb, 130L * mb)
        )
        store.mergeRouterRecords(records, mapOf("192.168.88.50" to dev(1_300L * mb, 140L * mb)), todayDate = past)
        val rec = store.loadRange(day, day).single()
        // Past day: local 300 MB is a genuine delta and larger than router delta 250 MB -> kept.
        assertEquals(300L * mb, rec.downloadBytes)
        assertEquals(40L * mb, rec.uploadBytes)
    }

    @Test
    fun sheetTotalMatchesCardAndRemainderClosesTheGap() {
        val cats = listOf(
            cat("cloud_updates", 200L * mb, 33L * mb),
            cat("streaming", 180L * mb, 41L * mb),
            cat("social", 140L * mb, 48L * mb)
        )
        val ledgerDown = 44L * 1024L * mb / 100 * 100 / 1 // placeholder replaced below
        val down = (44.31 * 1024 * mb).toLong()
        val up = (21.50 * 1024 * mb).toLong()
        val r = DeepUsageReconciler.reconcile(down + up, down, up, breakdown(cats))
        assertTrue(r.usesLedgerTotal)
        assertEquals(down + up, r.totalBytes)
        assertEquals(down, r.downloadBytes)
        assertEquals(up, r.uploadBytes)
        val classified = cats.sumOf { it.totalBytes }
        assertEquals(classified, r.classifiedBytes)
        assertEquals(down + up - classified, r.unclassifiedBytes)
        assertEquals(r.totalBytes, r.classifiedBytes + r.unclassifiedBytes)
        assertEquals(r.unclassifiedBytes, r.unclassifiedDownloadBytes + r.unclassifiedUploadBytes)
        assertFalse(r.classifiedExceedsTotal)
        assertTrue(ledgerDown > 0)
    }

    @Test
    fun sheetFallsBackToDeepTotalWhenNoLedgerRow() {
        val cats = listOf(cat("streaming", 10L * mb, 2L * mb))
        val r = DeepUsageReconciler.reconcile(null, null, null, breakdown(cats))
        assertFalse(r.usesLedgerTotal)
        assertEquals(12L * mb, r.totalBytes)
        assertEquals(0L, r.unclassifiedBytes)
    }

    @Test
    fun classifiedAboveLedgerIsFlaggedWithoutNegativeRemainder() {
        val cats = listOf(cat("streaming", 900L * mb, 100L * mb))
        val r = DeepUsageReconciler.reconcile(500L * mb, 400L * mb, 100L * mb, breakdown(cats))
        assertEquals(500L * mb, r.totalBytes)
        assertTrue(r.classifiedExceedsTotal)
        assertEquals(0L, r.unclassifiedBytes)
    }

    @Test
    fun fullyClassifiedTrafficHasNoRemainderRow() {
        val cats = listOf(cat("streaming", 300L * mb, 100L * mb))
        val r = DeepUsageReconciler.reconcile(400L * mb, 300L * mb, 100L * mb, breakdown(cats))
        assertEquals(0L, r.unclassifiedBytes)
        assertFalse(r.classifiedExceedsTotal)
    }
}
