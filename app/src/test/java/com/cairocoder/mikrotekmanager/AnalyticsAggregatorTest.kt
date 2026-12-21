package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AnalyticsAggregator
import com.cairocoder.mikrotekmanager.data.AnalyticsDatePreset
import com.cairocoder.mikrotekmanager.data.AnalyticsSortOption
import com.cairocoder.mikrotekmanager.data.DailyDeviceUsage
import com.cairocoder.mikrotekmanager.model.DeviceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnalyticsAggregatorTest {

    private val sampleRecords = listOf(
        DailyDeviceUsage("2026-12-18", "AA:01", 1000L, 200L, "TV Living", "192.168.88.10", "Samsung", DeviceType.TV),
        DailyDeviceUsage("2026-12-19", "AA:01", 2000L, 300L, "TV Living", "192.168.88.10", "Samsung", DeviceType.TV),
        DailyDeviceUsage("2026-12-19", "AA:02", 500L, 1500L, "Work Laptop", "192.168.88.11", "Apple", DeviceType.LAPTOP),
        DailyDeviceUsage("2026-12-21", "AA:02", 1500L, 500L, "Work Laptop", "192.168.88.11", "Apple", DeviceType.LAPTOP),
        DailyDeviceUsage("2026-12-21", "AA:03", 1000L, 1000L, "Alpha Phone", "192.168.88.12", "Xiaomi", DeviceType.PHONE),
        // Outside range
        DailyDeviceUsage("2026-12-10", "AA:01", 99999L, 99999L, "TV Living", "192.168.88.10", "Samsung", DeviceType.TV)
    )

    @Test
    fun inclusiveRangeFilteringTotalsDailySeriesAndShares() {
        val from = LocalDate.of(2026, 12, 18)
        val to = LocalDate.of(2026, 12, 21)
        val report = AnalyticsAggregator.buildReport(sampleRecords, from, to)

        // 4 calendar days: Dec 18, 19, 20 (zero), 21
        assertEquals(4, report.dayCount)
        assertEquals(4, report.dailySeries.size)
        assertEquals(0L, report.dailySeries[2].totalBytes) // Dec 20 has 0 bytes

        // Totals: down = 1000+2000+500+1500+1000 = 6000; up = 200+300+1500+500+1000 = 3500; total = 9500
        assertEquals(6000L, report.totalDownloadBytes)
        assertEquals(3500L, report.totalUploadBytes)
        assertEquals(9500L, report.totalBytes)
        assertEquals(3, report.activeDeviceCount)
        assertEquals(9500L / 4L, report.dailyAverageBytes)

        // Share percentages sum to ~100%
        val shareSum = report.devices.sumOf { it.sharePercent.toDouble() }
        assertEquals(100.0, shareSum, 0.05)

        // Default sort is TOP_USAGE: Work Laptop (4000) > TV Living (3500) > Alpha Phone (2000)
        assertEquals("AA:02", report.devices[0].mac)
        assertEquals("AA:01", report.devices[1].mac)
        assertEquals("AA:03", report.devices[2].mac)
    }

    @Test
    fun sortingModesAndSearchFilter() {
        val from = LocalDate.of(2026, 12, 18)
        val to = LocalDate.of(2026, 12, 21)

        val byDownload = AnalyticsAggregator.buildReport(sampleRecords, from, to, AnalyticsSortOption.DOWNLOAD)
        assertEquals("AA:01", byDownload.devices[0].mac) // 3000 down
        assertEquals("AA:02", byDownload.devices[1].mac) // 2000 down

        val byUpload = AnalyticsAggregator.buildReport(sampleRecords, from, to, AnalyticsSortOption.UPLOAD)
        assertEquals("AA:02", byUpload.devices[0].mac) // 2000 up
        assertEquals("AA:03", byUpload.devices[1].mac) // 1000 up

        val byName = AnalyticsAggregator.buildReport(sampleRecords, from, to, AnalyticsSortOption.NAME)
        assertEquals("Alpha Phone", byName.devices[0].displayName)
        assertEquals("TV Living", byName.devices[1].displayName)
        assertEquals("Work Laptop", byName.devices[2].displayName)

        val searched = AnalyticsAggregator.buildReport(sampleRecords, from, to, searchQuery = "samsung")
        assertEquals(1, searched.devices.size)
        assertEquals("AA:01", searched.devices[0].mac)
    }

    @Test
    fun swappedDatesAreNormalizedAutomatically() {
        val report = AnalyticsAggregator.buildReport(
            sampleRecords,
            fromDate = LocalDate.of(2026, 12, 21),
            toDate = LocalDate.of(2026, 12, 18)
        )
        assertEquals(LocalDate.of(2026, 12, 18), report.fromDate)
        assertEquals(LocalDate.of(2026, 12, 21), report.toDate)
        assertEquals(9500L, report.totalBytes)
    }

    @Test
    fun datePresetsComputeExpectedRanges() {
        val today = LocalDate.of(2026, 12, 21)
        assertEquals(today to today, AnalyticsDatePreset.TODAY.dateRange(today))
        assertEquals(LocalDate.of(2026, 12, 20) to LocalDate.of(2026, 12, 20), AnalyticsDatePreset.YESTERDAY.dateRange(today))
        assertEquals(LocalDate.of(2026, 12, 15) to today, AnalyticsDatePreset.LAST_7_DAYS.dateRange(today))
        assertEquals(LocalDate.of(2026, 11, 22) to today, AnalyticsDatePreset.LAST_30_DAYS.dateRange(today))
        assertEquals(LocalDate.of(2026, 12, 1) to today, AnalyticsDatePreset.THIS_MONTH.dateRange(today))
    }

    @Test
    fun exportCsvIncludesHeaderDevicesAndTotalRow() {
        val report = AnalyticsAggregator.buildReport(
            sampleRecords,
            LocalDate.of(2026, 12, 18),
            LocalDate.of(2026, 12, 21)
        )
        val csv = AnalyticsAggregator.exportCsv(report)
        val lines = csv.trim().lines()
        assertEquals(5, lines.size) // header + 3 devices + TOTAL
        assertTrue(lines.first().startsWith("Date Range,Device Name,IP,MAC"))
        assertTrue(lines.last().contains(",TOTAL,"))
        assertTrue(lines.last().contains(",9500,"))
    }
}
