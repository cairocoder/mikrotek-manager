package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.util.AppLanguage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class ActivityEventType {
    DEVICE_APPROVED,
    DEVICE_BLOCKED,
    DEVICE_PAUSED,
    DEVICE_UNPAUSED,
    CATEGORY_CHANGED,
    APP_BLOCK_CHANGED,
    SAFE_DNS_CHANGED,
    WEB_BLOCK_CHANGED,
    CATEGORY_RULES_APPLIED,
    ROUTER_REBOOTED
}

data class ActivityLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val type: ActivityEventType,
    val deviceName: String = "",
    val macAddress: String = "",
    val detailAr: String,
    val detailEn: String
) {
    fun detail(lang: AppLanguage): String = if (lang == AppLanguage.EN) detailEn else detailAr
}

class ActivityLogStore(private val file: File, private val maxEntries: Int = 200) {

    private val entries = ArrayList<ActivityLogEntry>()
    private var loaded = false

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        if (!file.exists()) return
        runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val type = runCatching {
                    ActivityEventType.valueOf(o.optString("type", ActivityEventType.DEVICE_APPROVED.name))
                }.getOrDefault(ActivityEventType.DEVICE_APPROVED)
                entries.add(
                    ActivityLogEntry(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        timestampMillis = o.optLong("ts", 0L),
                        type = type,
                        deviceName = o.optString("deviceName", ""),
                        macAddress = o.optString("mac", ""),
                        detailAr = o.optString("detailAr", ""),
                        detailEn = o.optString("detailEn", "")
                    )
                )
            }
        }
    }

    @Synchronized
    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            for (e in entries) {
                arr.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("ts", e.timestampMillis)
                        .put("type", e.type.name)
                        .put("deviceName", e.deviceName)
                        .put("mac", e.macAddress)
                        .put("detailAr", e.detailAr)
                        .put("detailEn", e.detailEn)
                )
            }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    @Synchronized
    fun log(
        type: ActivityEventType,
        detailAr: String,
        detailEn: String,
        deviceName: String = "",
        macAddress: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): ActivityLogEntry {
        ensureLoaded()
        val entry = ActivityLogEntry(
            timestampMillis = timestampMillis,
            type = type,
            deviceName = deviceName,
            macAddress = macAddress.uppercase(),
            detailAr = detailAr,
            detailEn = detailEn
        )
        entries.add(0, entry)
        while (entries.size > maxEntries) {
            entries.removeAt(entries.lastIndex)
        }
        persist()
        return entry
    }

    @Synchronized
    fun getAll(): List<ActivityLogEntry> {
        ensureLoaded()
        return entries.toList()
    }

    @Synchronized
    fun clear() {
        ensureLoaded()
        entries.clear()
        persist()
    }
}
