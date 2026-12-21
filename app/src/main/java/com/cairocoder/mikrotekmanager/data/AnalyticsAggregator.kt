package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.Formatters
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class AnalyticsSortOption(val labelAr: String, val labelEn: String) {
    TOP_USAGE("الأعلى استهلاكاً", "Top Usage"),
    DOWNLOAD("التحميل", "Download"),
    UPLOAD("الرفع", "Upload"),
    NAME("الاسم", "Name");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

enum class AnalyticsDatePreset(val labelAr: String, val labelEn: String) {
    TODAY("اليوم", "Today"),
    YESTERDAY("أمس", "Yesterday"),
    LAST_7_DAYS("آخر 7 أيام", "7 Days"),
    LAST_30_DAYS("آخر 30 يوم", "30 Days"),
    THIS_MONTH("هذا الشهر", "This Month");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr

    fun dateRange(today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> = when (this) {
        TODAY -> today to today
        YESTERDAY -> today.minusDays(1) to today.minusDays(1)
        LAST_7_DAYS -> today.minusDays(6) to today
        LAST_30_DAYS -> today.minusDays(29) to today
        THIS_MONTH -> today.withDayOfMonth(1) to today
    }
}

data class DailyUsagePoint(
    val date: String,
    val downloadBytes: Long,
    val uploadBytes: Long
) {
    val totalBytes: Long
        get() = downloadBytes + uploadBytes
}

data class CategoryUsageSummary(
    val categoryId: String,
    val nameAr: String,
    val nameEn: String,
    val colorHex: Long,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val totalBytes: Long,
    val deviceCount: Int,
    val sharePercent: Float
) {
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) nameEn else nameAr
}

data class DeviceAnalyticsRow(
    val mac: String,
    val displayName: String,
    val ip: String,
    val vendorHint: String,
    val deviceType: DeviceType,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val totalBytes: Long,
    val sharePercent: Float,
    val dailyBreakdown: List<DailyUsagePoint>,
    val categoryId: String? = null
)

data class AnalyticsReport(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val totalDownloadBytes: Long,
    val totalUploadBytes: Long,
    val totalBytes: Long,
    val activeDeviceCount: Int,
    val dayCount: Int,
    val dailyAverageBytes: Long,
    val dailySeries: List<DailyUsagePoint>,
    val devices: List<DeviceAnalyticsRow>,
    val categorySummaries: List<CategoryUsageSummary> = emptyList()
) {
    companion object {
        fun empty(fromDate: LocalDate, toDate: LocalDate): AnalyticsReport {
            val start = if (fromDate <= toDate) fromDate else toDate
            val end = if (fromDate <= toDate) toDate else fromDate
            val days = (ChronoUnit.DAYS.between(start, end) + 1).toInt().coerceAtLeast(1)
            return AnalyticsReport(
                fromDate = start,
                toDate = end,
                totalDownloadBytes = 0L,
                totalUploadBytes = 0L,
                totalBytes = 0L,
                activeDeviceCount = 0,
                dayCount = days,
                dailyAverageBytes = 0L,
                dailySeries = emptyList(),
                devices = emptyList()
            )
        }
    }
}

object AnalyticsAggregator {

    fun buildReport(
        records: List<DailyDeviceUsage>,
        fromDate: LocalDate,
        toDate: LocalDate,
        sortOption: AnalyticsSortOption = AnalyticsSortOption.TOP_USAGE,
        searchQuery: String = "",
        liveDevicesByKey: Map<String, NetworkDevice> = emptyMap(),
        selectedCategoryId: String? = null,
        categoriesById: Map<String, DeviceCategory> = emptyMap(),
        deviceCategoriesByMac: Map<String, String> = emptyMap()
    ): AnalyticsReport {
        val start = if (fromDate <= toDate) fromDate else toDate
        val end = if (fromDate <= toDate) toDate else fromDate
        val dayCount = (ChronoUnit.DAYS.between(start, end) + 1).toInt().coerceAtLeast(1)

        val allInRange = records.filter { rec ->
            val d = runCatching { LocalDate.parse(rec.date, UsageHistoryStore.DATE_FMT) }.getOrNull()
            d != null && !d.isBefore(start) && !d.isAfter(end)
        }

        fun resolveCategoryId(key: String): String? {
            val upper = key.trim().uppercase(Locale.US)
            return liveDevicesByKey[key]?.categoryId
                ?: liveDevicesByKey[upper]?.categoryId
                ?: deviceCategoriesByMac[upper]
        }

        // Compute category summaries across all devices in the date range
        val catDown = LinkedHashMap<String, Long>()
        val catUp = LinkedHashMap<String, Long>()
        val catMacs = LinkedHashMap<String, MutableSet<String>>()
        var allRangeTotal = 0L
        for (rec in allInRange) {
            val dn = rec.downloadBytes.coerceAtLeast(0L)
            val up = rec.uploadBytes.coerceAtLeast(0L)
            allRangeTotal += dn + up
            val catId = resolveCategoryId(rec.mac) ?: "__uncategorized__"
            catDown[catId] = (catDown[catId] ?: 0L) + dn
            catUp[catId] = (catUp[catId] ?: 0L) + up
            catMacs.getOrPut(catId) { LinkedHashSet() }.add(rec.mac)
        }
        val categorySummaries = catDown.keys.mapNotNull { catId ->
            val dn = catDown[catId] ?: 0L
            val up = catUp[catId] ?: 0L
            val tot = dn + up
            if (tot <= 0L) return@mapNotNull null
            val cat = categoriesById[catId]
            val share = if (allRangeTotal > 0L) (tot.toDouble() * 100.0 / allRangeTotal.toDouble()).toFloat() else 0f
            CategoryUsageSummary(
                categoryId = catId,
                nameAr = cat?.nameAr ?: "غير مصنّف",
                nameEn = cat?.nameEn ?: "Uncategorized",
                colorHex = cat?.colorHex ?: 0xFF64748BL,
                downloadBytes = dn,
                uploadBytes = up,
                totalBytes = tot,
                deviceCount = catMacs[catId]?.size ?: 0,
                sharePercent = share
            )
        }.sortedByDescending { it.totalBytes }

        val inRange = if (selectedCategoryId.isNullOrBlank()) {
            allInRange
        } else {
            allInRange.filter { rec -> resolveCategoryId(rec.mac) == selectedCategoryId }
        }

        val dailyDown = HashMap<String, Long>()
        val dailyUp = HashMap<String, Long>()
        for (rec in inRange) {
            dailyDown[rec.date] = (dailyDown[rec.date] ?: 0L) + rec.downloadBytes.coerceAtLeast(0L)
            dailyUp[rec.date] = (dailyUp[rec.date] ?: 0L) + rec.uploadBytes.coerceAtLeast(0L)
        }

        val dailySeries = ArrayList<DailyUsagePoint>(dayCount)
        var cursor = start
        while (!cursor.isAfter(end)) {
            val key = cursor.format(UsageHistoryStore.DATE_FMT)
            dailySeries.add(
                DailyUsagePoint(
                    date = key,
                    downloadBytes = dailyDown[key] ?: 0L,
                    uploadBytes = dailyUp[key] ?: 0L
                )
            )
            cursor = cursor.plusDays(1)
        }

        val byDevice = LinkedHashMap<String, MutableList<DailyDeviceUsage>>()
        for (rec in inRange) {
            byDevice.getOrPut(rec.mac) { mutableListOf() }.add(rec)
        }

        var grandDown = 0L
        var grandUp = 0L
        for (rec in inRange) {
            grandDown += rec.downloadBytes.coerceAtLeast(0L)
            grandUp += rec.uploadBytes.coerceAtLeast(0L)
        }
        val grandTotal = grandDown + grandUp

        val allDeviceRows = byDevice.map { (key, deviceRecords) ->
            val sortedRecords = deviceRecords.sortedBy { it.date }
            val latest = sortedRecords.last()
            val live = liveDevicesByKey[key]

            val devDown = sortedRecords.sumOf { it.downloadBytes.coerceAtLeast(0L) }
            val devUp = sortedRecords.sumOf { it.uploadBytes.coerceAtLeast(0L) }
            val devTotal = devDown + devUp
            val share = if (grandTotal > 0L) (devTotal.toDouble() * 100.0 / grandTotal.toDouble()).toFloat() else 0f

            val breakdownMap = LinkedHashMap<String, Pair<Long, Long>>()
            for (r in sortedRecords) {
                val cur = breakdownMap[r.date] ?: (0L to 0L)
                breakdownMap[r.date] = (cur.first + r.downloadBytes.coerceAtLeast(0L)) to (cur.second + r.uploadBytes.coerceAtLeast(0L))
            }
            val breakdown = breakdownMap.entries.map { (date, pair) ->
                DailyUsagePoint(date = date, downloadBytes = pair.first, uploadBytes = pair.second)
            }

            val displayName = live?.displayName?.ifBlank { null }
                ?: latest.deviceName.ifBlank { null }
                ?: latest.ip.ifBlank { key }
            val ip = live?.ip?.ifBlank { null } ?: latest.ip
            val vendor = live?.vendorName?.ifBlank { null } ?: latest.vendorHint
            val type = live?.deviceType?.takeIf { it != DeviceType.OTHER } ?: latest.deviceType

            DeviceAnalyticsRow(
                mac = key,
                displayName = displayName,
                ip = ip,
                vendorHint = vendor,
                deviceType = type,
                downloadBytes = devDown,
                uploadBytes = devUp,
                totalBytes = devTotal,
                sharePercent = share,
                dailyBreakdown = breakdown,
                categoryId = resolveCategoryId(key)
            )
        }

        val activeCount = allDeviceRows.count { it.totalBytes > 0L }

        val query = searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = if (query.isEmpty()) {
            allDeviceRows
        } else {
            allDeviceRows.filter { row ->
                row.displayName.lowercase(Locale.ROOT).contains(query) ||
                    row.ip.lowercase(Locale.ROOT).contains(query) ||
                    row.mac.lowercase(Locale.ROOT).contains(query) ||
                    row.vendorHint.lowercase(Locale.ROOT).contains(query)
            }
        }

        val sorted = when (sortOption) {
            AnalyticsSortOption.TOP_USAGE -> filtered.sortedWith(
                compareByDescending<DeviceAnalyticsRow> { it.totalBytes }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            AnalyticsSortOption.DOWNLOAD -> filtered.sortedWith(
                compareByDescending<DeviceAnalyticsRow> { it.downloadBytes }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            AnalyticsSortOption.UPLOAD -> filtered.sortedWith(
                compareByDescending<DeviceAnalyticsRow> { it.uploadBytes }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            AnalyticsSortOption.NAME -> filtered.sortedBy { it.displayName.lowercase(Locale.ROOT) }
        }

        return AnalyticsReport(
            fromDate = start,
            toDate = end,
            totalDownloadBytes = grandDown,
            totalUploadBytes = grandUp,
            totalBytes = grandTotal,
            activeDeviceCount = activeCount,
            dayCount = dayCount,
            dailyAverageBytes = if (dayCount > 0) grandTotal / dayCount else 0L,
            dailySeries = dailySeries,
            devices = sorted,
            categorySummaries = categorySummaries
        )
    }

    fun exportCsv(report: AnalyticsReport): String {
        val sb = StringBuilder()
        val rangeLabel = report.fromDate.format(UsageHistoryStore.DATE_FMT) + ".." + report.toDate.format(UsageHistoryStore.DATE_FMT)
        sb.appendLine("Date Range,Device Name,IP,MAC,Vendor,Download Bytes,Upload Bytes,Total Bytes,Download,Upload,Total,Share %")
        for (row in report.devices) {
            sb.append(csvEscape(rangeLabel)).append(',')
            sb.append(csvEscape(row.displayName)).append(',')
            sb.append(csvEscape(row.ip)).append(',')
            sb.append(csvEscape(row.mac)).append(',')
            sb.append(csvEscape(row.vendorHint)).append(',')
            sb.append(row.downloadBytes).append(',')
            sb.append(row.uploadBytes).append(',')
            sb.append(row.totalBytes).append(',')
            sb.append(csvEscape(Formatters.formatBytes(row.downloadBytes))).append(',')
            sb.append(csvEscape(Formatters.formatBytes(row.uploadBytes))).append(',')
            sb.append(csvEscape(Formatters.formatBytes(row.totalBytes))).append(',')
            sb.append(String.format(Locale.US, "%.1f", row.sharePercent)).appendLine()
        }
        sb.append(csvEscape(rangeLabel)).append(',')
        sb.append("TOTAL").append(",,,")
        sb.append(',').append(report.totalDownloadBytes)
        sb.append(',').append(report.totalUploadBytes)
        sb.append(',').append(report.totalBytes)
        sb.append(',').append(csvEscape(Formatters.formatBytes(report.totalDownloadBytes)))
        sb.append(',').append(csvEscape(Formatters.formatBytes(report.totalUploadBytes)))
        sb.append(',').append(csvEscape(Formatters.formatBytes(report.totalBytes)))
        sb.append(",100.0").appendLine()
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }
}
