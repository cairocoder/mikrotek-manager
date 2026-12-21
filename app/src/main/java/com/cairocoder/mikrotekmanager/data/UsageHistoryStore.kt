package com.cairocoder.mikrotekmanager.data

import android.content.Context
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class DailyDeviceUsage(
    val date: String,
    val mac: String,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val deviceName: String = "",
    val ip: String = "",
    val vendorHint: String = "",
    val deviceType: DeviceType = DeviceType.OTHER
) {
    val totalBytes: Long
        get() = downloadBytes + uploadBytes
}

data class DeviceCounterBaseline(
    val mac: String,
    val lastQueueDownload: Long,
    val lastQueueUpload: Long,
    val lastUpdatedEpochMillis: Long
)

data class RouterUsageRecord(
    val date: String,
    val ip: String,
    val downloadBytes: Long,
    val uploadBytes: Long
)

/**
 * Local persistent daily per-device usage ledger with reboot-safe and counter-reset-safe delta tracking.
 * Stored as an atomic JSON file in app internal storage (up to 180 days of history).
 */
class UsageHistoryStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, FILE_NAME))

    private val lock = Any()

    private data class LedgerState(
        val baselines: MutableMap<String, DeviceCounterBaseline> = LinkedHashMap(),
        val days: MutableMap<String, MutableMap<String, DailyDeviceUsage>> = LinkedHashMap()
    )

    fun recordSnapshot(
        devices: List<NetworkDevice>,
        todayDate: LocalDate = LocalDate.now(),
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        if (devices.isEmpty()) return false
        val state = readStateLocked()
        val todayKey = todayDate.format(DATE_FMT)
        val dayMap = state.days.getOrPut(todayKey) { LinkedHashMap() }
        var changed = false

        for (device in devices) {
            val key = deviceKey(device.macAddress, device.ip)
            if (key.isBlank()) continue

            val curDown = device.downloadBytes.coerceAtLeast(0L)
            val curUp = device.uploadBytes.coerceAtLeast(0L)
            val prev = state.baselines[key]

            val deltaDown: Long
            val deltaUp: Long
            if (prev == null) {
                deltaDown = curDown
                deltaUp = curUp
            } else {
                deltaDown = if (curDown >= prev.lastQueueDownload) curDown - prev.lastQueueDownload else curDown
                deltaUp = if (curUp >= prev.lastQueueUpload) curUp - prev.lastQueueUpload else curUp
            }

            if (prev == null || prev.lastQueueDownload != curDown || prev.lastQueueUpload != curUp) {
                state.baselines[key] = DeviceCounterBaseline(
                    mac = key,
                    lastQueueDownload = curDown,
                    lastQueueUpload = curUp,
                    lastUpdatedEpochMillis = nowMillis
                )
                changed = true
            }

            val existing = dayMap[key]
            val bestName = device.displayName
            val bestVendor = device.vendorName
            val bestIp = device.ip
            val bestType = device.deviceType

            if (deltaDown > 0L || deltaUp > 0L) {
                dayMap[key] = DailyDeviceUsage(
                    date = todayKey,
                    mac = key,
                    downloadBytes = (existing?.downloadBytes ?: 0L) + deltaDown,
                    uploadBytes = (existing?.uploadBytes ?: 0L) + deltaUp,
                    deviceName = bestName.ifBlank { existing?.deviceName.orEmpty() },
                    ip = bestIp.ifBlank { existing?.ip.orEmpty() },
                    vendorHint = bestVendor.ifBlank { existing?.vendorHint.orEmpty() },
                    deviceType = if (bestType != DeviceType.OTHER) bestType else (existing?.deviceType ?: DeviceType.OTHER)
                )
                changed = true
            } else if (existing != null) {
                val updated = existing.copy(
                    deviceName = bestName.ifBlank { existing.deviceName },
                    ip = bestIp.ifBlank { existing.ip },
                    vendorHint = bestVendor.ifBlank { existing.vendorHint },
                    deviceType = if (bestType != DeviceType.OTHER) bestType else existing.deviceType
                )
                if (updated != existing) {
                    dayMap[key] = updated
                    changed = true
                }
            }
        }

        if (dayMap.isEmpty()) {
            state.days.remove(todayKey)
        }

        val pruned = pruneOldDaysLocked(state, todayDate)
        if (changed || pruned) {
            writeStateLocked(state)
        }
        changed || pruned
    }

    fun mergeRouterRecords(
        records: List<RouterUsageRecord>,
        devicesByIp: Map<String, NetworkDevice> = emptyMap(),
        todayDate: LocalDate = LocalDate.now()
    ): Int = synchronized(lock) {
        if (records.isEmpty()) return 0
        val state = readStateLocked()
        var mergedCount = 0

        for (rec in records) {
            val parsedDate = runCatching { LocalDate.parse(rec.date, DATE_FMT) }.getOrNull() ?: continue
            val cleanIp = rec.ip.substringBefore("/").trim()
            if (cleanIp.isBlank()) continue
            val down = rec.downloadBytes.coerceAtLeast(0L)
            val up = rec.uploadBytes.coerceAtLeast(0L)
            if (down == 0L && up == 0L) continue

            val matchedDevice = devicesByIp[cleanIp]
            val key = deviceKey(matchedDevice?.macAddress.orEmpty(), cleanIp)
            val dateKey = parsedDate.format(DATE_FMT)
            val dayMap = state.days.getOrPut(dateKey) { LinkedHashMap() }
            val existing = dayMap[key]

            val mergedDown = maxOf(existing?.downloadBytes ?: 0L, down)
            val mergedUp = maxOf(existing?.uploadBytes ?: 0L, up)

            val next = DailyDeviceUsage(
                date = dateKey,
                mac = key,
                downloadBytes = mergedDown,
                uploadBytes = mergedUp,
                deviceName = matchedDevice?.displayName?.ifBlank { null } ?: existing?.deviceName.orEmpty().ifBlank { cleanIp },
                ip = cleanIp,
                vendorHint = matchedDevice?.vendorName?.ifBlank { null } ?: existing?.vendorHint.orEmpty(),
                deviceType = matchedDevice?.deviceType?.takeIf { it != DeviceType.OTHER } ?: (existing?.deviceType ?: DeviceType.OTHER)
            )
            if (next != existing) {
                dayMap[key] = next
                mergedCount++
            }
        }

        pruneOldDaysLocked(state, todayDate)
        if (mergedCount > 0) {
            writeStateLocked(state)
        }
        mergedCount
    }

    fun seedDemoHistoryIfEmpty(
        devices: List<NetworkDevice>,
        todayDate: LocalDate = LocalDate.now()
    ) = synchronized(lock) {
        val state = readStateLocked()
        if (state.days.size >= 3 || devices.isEmpty()) return
        val approved = devices.filter { it.downloadBytes > 0L || it.uploadBytes > 0L }.ifEmpty { devices }
        val multipliers = listOf(0.85, 1.15, 0.72, 1.30, 0.94, 1.08, 0.65, 1.22, 0.90, 1.05, 0.78, 1.18, 0.96)
        for (daysAgo in 1..13) {
            val dateKey = todayDate.minusDays(daysAgo.toLong()).format(DATE_FMT)
            if (state.days.containsKey(dateKey)) continue
            val dayMap = LinkedHashMap<String, DailyDeviceUsage>()
            val factor = multipliers[(daysAgo - 1) % multipliers.size]
            for ((idx, d) in approved.withIndex()) {
                val key = deviceKey(d.macAddress, d.ip)
                if (key.isBlank()) continue
                val deviceVar = 0.75 + ((idx * 17 + daysAgo * 13) % 50) / 100.0
                val baseDown = d.downloadBytes.coerceAtLeast(180L * 1024L * 1024L)
                val baseUp = d.uploadBytes.coerceAtLeast(35L * 1024L * 1024L)
                dayMap[key] = DailyDeviceUsage(
                    date = dateKey,
                    mac = key,
                    downloadBytes = (baseDown * factor * deviceVar).toLong(),
                    uploadBytes = (baseUp * factor * deviceVar).toLong(),
                    deviceName = d.displayName,
                    ip = d.ip,
                    vendorHint = d.vendorName,
                    deviceType = d.deviceType
                )
            }
            if (dayMap.isNotEmpty()) {
                state.days[dateKey] = dayMap
            }
        }
        writeStateLocked(state)
    }

    fun loadAllRecords(): List<DailyDeviceUsage> = synchronized(lock) {
        val state = readStateLocked()
        state.days.values.flatMap { it.values }
    }

    fun loadRange(fromDate: LocalDate, toDate: LocalDate): List<DailyDeviceUsage> = synchronized(lock) {
        val start = if (fromDate <= toDate) fromDate else toDate
        val end = if (fromDate <= toDate) toDate else fromDate
        val state = readStateLocked()
        val result = mutableListOf<DailyDeviceUsage>()
        for ((dateStr, entries) in state.days) {
            val d = runCatching { LocalDate.parse(dateStr, DATE_FMT) }.getOrNull() ?: continue
            if (!d.isBefore(start) && !d.isAfter(end)) {
                result.addAll(entries.values)
            }
        }
        result
    }

    fun loadBaselines(): Map<String, DeviceCounterBaseline> = synchronized(lock) {
        readStateLocked().baselines.toMap()
    }

    private fun pruneOldDaysLocked(state: LedgerState, todayDate: LocalDate): Boolean {
        val cutoff = todayDate.minusDays(MAX_RETENTION_DAYS.toLong())
        val iterator = state.days.keys.iterator()
        var removed = false
        while (iterator.hasNext()) {
            val dateStr = iterator.next()
            val parsed = runCatching { LocalDate.parse(dateStr, DATE_FMT) }.getOrNull()
            if (parsed == null || parsed.isBefore(cutoff)) {
                iterator.remove()
                removed = true
            }
        }
        return removed
    }

    private fun readStateLocked(): LedgerState {
        if (!storageFile.exists()) return LedgerState()
        return runCatching {
            val text = storageFile.readText(Charsets.UTF_8)
            if (text.isBlank()) return LedgerState()
            val root = JSONObject(text)
            val state = LedgerState()

            val baselinesObj = root.optJSONObject("baselines")
            if (baselinesObj != null) {
                val keys = baselinesObj.keys()
                while (keys.hasNext()) {
                    val mac = keys.next()
                    val obj = baselinesObj.optJSONObject(mac) ?: continue
                    state.baselines[mac] = DeviceCounterBaseline(
                        mac = mac,
                        lastQueueDownload = obj.optLong("down", 0L).coerceAtLeast(0L),
                        lastQueueUpload = obj.optLong("up", 0L).coerceAtLeast(0L),
                        lastUpdatedEpochMillis = obj.optLong("ts", 0L)
                    )
                }
            }

            val daysObj = root.optJSONObject("days")
            if (daysObj != null) {
                val dateKeys = daysObj.keys()
                while (dateKeys.hasNext()) {
                    val dateKey = dateKeys.next()
                    val dayObj = daysObj.optJSONObject(dateKey) ?: continue
                    val dayMap = LinkedHashMap<String, DailyDeviceUsage>()
                    val macKeys = dayObj.keys()
                    while (macKeys.hasNext()) {
                        val mac = macKeys.next()
                        val entry = dayObj.optJSONObject(mac) ?: continue
                        val typeName = entry.optString("type", DeviceType.OTHER.name)
                        val deviceType = runCatching { DeviceType.valueOf(typeName) }.getOrDefault(DeviceType.OTHER)
                        dayMap[mac] = DailyDeviceUsage(
                            date = dateKey,
                            mac = mac,
                            downloadBytes = entry.optLong("down", 0L).coerceAtLeast(0L),
                            uploadBytes = entry.optLong("up", 0L).coerceAtLeast(0L),
                            deviceName = entry.optString("name", ""),
                            ip = entry.optString("ip", ""),
                            vendorHint = entry.optString("vendor", ""),
                            deviceType = deviceType
                        )
                    }
                    if (dayMap.isNotEmpty()) {
                        state.days[dateKey] = dayMap
                    }
                }
            }
            state
        }.getOrDefault(LedgerState())
    }

    private fun writeStateLocked(state: LedgerState) {
        val root = JSONObject()
        root.put("version", SCHEMA_VERSION)

        val baselinesObj = JSONObject()
        for ((mac, b) in state.baselines) {
            baselinesObj.put(
                mac,
                JSONObject()
                    .put("down", b.lastQueueDownload)
                    .put("up", b.lastQueueUpload)
                    .put("ts", b.lastUpdatedEpochMillis)
            )
        }
        root.put("baselines", baselinesObj)

        val daysObj = JSONObject()
        for ((dateKey, dayMap) in state.days) {
            val dayObj = JSONObject()
            for ((mac, usage) in dayMap) {
                dayObj.put(
                    mac,
                    JSONObject()
                        .put("down", usage.downloadBytes)
                        .put("up", usage.uploadBytes)
                        .put("name", usage.deviceName)
                        .put("ip", usage.ip)
                        .put("vendor", usage.vendorHint)
                        .put("type", usage.deviceType.name)
                )
            }
            daysObj.put(dateKey, dayObj)
        }
        root.put("days", daysObj)

        storageFile.parentFile?.mkdirs()
        val tmpFile = File(storageFile.parentFile, storageFile.name + ".tmp")
        tmpFile.writeText(root.toString(), Charsets.UTF_8)
        if (!tmpFile.renameTo(storageFile)) {
            tmpFile.copyTo(storageFile, overwrite = true)
            tmpFile.delete()
        }
    }

    companion object {
        const val FILE_NAME = "usage_history_v1.json"
        const val SCHEMA_VERSION = 1
        const val MAX_RETENTION_DAYS = 180
        val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        fun deviceKey(macAddress: String, ip: String): String {
            val cleanMac = macAddress.trim().uppercase()
            if (cleanMac.isNotBlank()) return cleanMac
            val cleanIp = ip.substringBefore("/").trim()
            return if (cleanIp.isNotBlank()) "IP:" + cleanIp else ""
        }

        fun parseRouterUsageDb(raw: String?): List<RouterUsageRecord> {
            if (raw.isNullOrBlank()) return emptyList()
            val results = mutableListOf<RouterUsageRecord>()
            for (rawLine in raw.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split("|")
                if (parts.size < 4) continue
                val dateStr = parts[0].trim()
                if (runCatching { LocalDate.parse(dateStr, DATE_FMT) }.isFailure) continue
                val ip = parts[1].trim().substringBefore("/")
                if (ip.isBlank()) continue
                val down = parts[2].trim().toLongOrNull() ?: continue
                val up = parts[3].trim().toLongOrNull() ?: continue
                if (down < 0L || up < 0L) continue
                results.add(
                    RouterUsageRecord(
                        date = dateStr,
                        ip = ip,
                        downloadBytes = down,
                        uploadBytes = up
                    )
                )
            }
            return results
        }
    }
}
