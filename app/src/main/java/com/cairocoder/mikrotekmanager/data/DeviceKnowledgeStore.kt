package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.util.OuiOnlineLookup
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class KnownDeviceRecord(
    val mac: String,
    val name: String = "",
    val vendor: String = "",
    val deviceType: DeviceType = DeviceType.OTHER,
    val osHint: String = "",
    val categoryId: String? = null,
    val lastSeenEpoch: Long = 0L,
    val exactModel: String = "",
    val discoverySource: String = ""
)

data class KnownVendorRecord(
    val oui6: String,
    val vendor: String,
    val deviceType: DeviceType = DeviceType.OTHER,
    val source: String = "auto",
    val learnedEpoch: Long = 0L
)

class DeviceKnowledgeStore(private val file: File) {

    private val devices = LinkedHashMap<String, KnownDeviceRecord>()
    private val vendors = LinkedHashMap<String, KnownVendorRecord>()
    private var loaded = false

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val byMac = root.optJSONObject("byMac")
            if (byMac != null) {
                val keys = byMac.keys()
                while (keys.hasNext()) {
                    val macKey = keys.next().trim().uppercase(Locale.US)
                    val obj = byMac.optJSONObject(macKey) ?: continue
                    val type = runCatching {
                        DeviceType.valueOf(obj.optString("deviceType", DeviceType.OTHER.name))
                    }.getOrDefault(DeviceType.OTHER)
                    val cat = obj.optString("categoryId", "").takeIf { it.isNotBlank() }
                    devices[macKey] = KnownDeviceRecord(
                        mac = macKey,
                        name = obj.optString("name", ""),
                        vendor = obj.optString("vendor", ""),
                        deviceType = type,
                        osHint = obj.optString("osHint", ""),
                        categoryId = cat,
                        lastSeenEpoch = obj.optLong("lastSeenEpoch", 0L),
                        exactModel = obj.optString("exactModel", ""),
                        discoverySource = obj.optString("discoverySource", "")
                    )
                }
            }
            val byOui = root.optJSONObject("byOui")
            if (byOui != null) {
                val keys = byOui.keys()
                while (keys.hasNext()) {
                    val ouiKey = keys.next().trim().uppercase(Locale.US)
                    val obj = byOui.optJSONObject(ouiKey) ?: continue
                    val vendorName = obj.optString("vendor", "").trim()
                    if (vendorName.isEmpty()) continue
                    val type = runCatching {
                        DeviceType.valueOf(obj.optString("deviceType", DeviceType.OTHER.name))
                    }.getOrDefault(DeviceType.OTHER)
                    vendors[ouiKey] = KnownVendorRecord(
                        oui6 = ouiKey,
                        vendor = vendorName,
                        deviceType = type,
                        source = obj.optString("source", "auto"),
                        learnedEpoch = obj.optLong("learnedEpoch", 0L)
                    )
                }
            }
        }
    }

    @Synchronized
    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            val byMac = JSONObject()
            for ((mac, rec) in devices) {
                val obj = JSONObject()
                    .put("name", rec.name)
                    .put("vendor", rec.vendor)
                    .put("deviceType", rec.deviceType.name)
                    .put("osHint", rec.osHint)
                    .put("categoryId", rec.categoryId ?: "")
                    .put("lastSeenEpoch", rec.lastSeenEpoch)
                    .put("exactModel", rec.exactModel)
                    .put("discoverySource", rec.discoverySource)
                byMac.put(mac, obj)
            }
            val byOui = JSONObject()
            for ((oui, rec) in vendors) {
                val obj = JSONObject()
                    .put("vendor", rec.vendor)
                    .put("deviceType", rec.deviceType.name)
                    .put("source", rec.source)
                    .put("learnedEpoch", rec.learnedEpoch)
                byOui.put(oui, obj)
            }
            val root = JSONObject()
                .put("version", 1)
                .put("byMac", byMac)
                .put("byOui", byOui)
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    @Synchronized
    fun getDevice(mac: String): KnownDeviceRecord? {
        ensureLoaded()
        val key = mac.trim().uppercase(Locale.US)
        if (key.isEmpty()) return null
        return devices[key]
    }

    @Synchronized
    fun getVendor(oui6: String): KnownVendorRecord? {
        ensureLoaded()
        val key = OuiOnlineLookup.normalizeOui6(oui6) ?: return null
        return vendors[key]
    }

    @Synchronized
    fun getAllKnownDevices(): Map<String, KnownDeviceRecord> {
        ensureLoaded()
        return devices.toMap()
    }

    @Synchronized
    fun getAllKnownVendors(): Map<String, String> {
        ensureLoaded()
        return vendors.mapValues { it.value.vendor }
    }

    @Synchronized
    fun recordVendor(
        oui6: String,
        vendor: String,
        deviceType: DeviceType = DeviceType.OTHER,
        source: String = "online",
        nowEpoch: Long = System.currentTimeMillis()
    ) {
        ensureLoaded()
        val key = OuiOnlineLookup.normalizeOui6(oui6) ?: return
        val cleanVendor = vendor.trim()
        if (cleanVendor.isEmpty()) return
        val existing = vendors[key]
        val mergedType = if (deviceType != DeviceType.OTHER) deviceType else (existing?.deviceType ?: DeviceType.OTHER)
        if (existing != null && existing.vendor == cleanVendor && existing.deviceType == mergedType) return
        vendors[key] = KnownVendorRecord(
            oui6 = key,
            vendor = cleanVendor,
            deviceType = mergedType,
            source = source,
            learnedEpoch = nowEpoch
        )
        persist()
    }

    @Synchronized
    fun recordDevice(
        mac: String,
        name: String? = null,
        vendor: String? = null,
        deviceType: DeviceType? = null,
        osHint: String? = null,
        categoryId: String? = null,
        updateCategory: Boolean = false,
        exactModel: String? = null,
        discoverySource: String? = null,
        nowEpoch: Long = System.currentTimeMillis()
    ) {
        ensureLoaded()
        val key = mac.trim().uppercase(Locale.US)
        if (key.isEmpty()) return
        val existing = devices[key]
        val cleanName = name?.trim().orEmpty()
        val cleanVendor = vendor?.trim().orEmpty()
        val cleanOs = osHint?.trim().orEmpty()
        val cleanModel = exactModel?.trim().orEmpty()
        val cleanSource = discoverySource?.trim().orEmpty()
        val merged = KnownDeviceRecord(
            mac = key,
            name = cleanName.ifBlank { existing?.name.orEmpty() },
            vendor = cleanVendor.ifBlank { existing?.vendor.orEmpty() },
            deviceType = when {
                deviceType != null && deviceType != DeviceType.OTHER -> deviceType
                existing != null && existing.deviceType != DeviceType.OTHER -> existing.deviceType
                else -> deviceType ?: DeviceType.OTHER
            },
            osHint = cleanOs.ifBlank { existing?.osHint.orEmpty() },
            categoryId = if (updateCategory) categoryId else existing?.categoryId,
            lastSeenEpoch = nowEpoch,
            exactModel = cleanModel.ifBlank { existing?.exactModel.orEmpty() },
            discoverySource = if (cleanModel.isNotBlank()) cleanSource.ifBlank { existing?.discoverySource.orEmpty() } else existing?.discoverySource.orEmpty()
        )
        devices[key] = merged
        if (merged.vendor.isNotBlank() && !isPrivateVendorLabel(merged.vendor)) {
            val oui = OuiOnlineLookup.normalizeOui6(key)
            if (oui != null && !vendors.containsKey(oui)) {
                vendors[oui] = KnownVendorRecord(
                    oui6 = oui,
                    vendor = merged.vendor,
                    deviceType = merged.deviceType,
                    source = "device",
                    learnedEpoch = nowEpoch
                )
            }
        }
        persist()
    }

    @Synchronized
    fun learnFromDevices(deviceList: List<NetworkDevice>, nowEpoch: Long = System.currentTimeMillis()) {
        ensureLoaded()
        var changed = false
        for (d in deviceList) {
            val key = d.macAddress.trim().uppercase(Locale.US)
            if (key.isEmpty()) continue
            val existing = devices[key]
            val usefulName = when {
                d.nickname.isNotBlank() -> d.nickname.trim()
                d.resolvedName.isNotBlank() && !d.resolvedName.equals(d.ip, ignoreCase = true) && !d.resolvedName.equals(key, ignoreCase = true) -> d.resolvedName.trim()
                d.hostName.isNotBlank() && !d.hostName.equals("localhost", ignoreCase = true) -> d.hostName.trim()
                else -> ""
            }
            val usefulVendor = d.vendorName.trim().takeIf { it.isNotBlank() && !isPrivateVendorLabel(it) }.orEmpty()
            val usefulOs = d.osHint.trim()
            val usefulType = d.deviceType

            val newName = usefulName.ifBlank { existing?.name.orEmpty() }
            val newVendor = usefulVendor.ifBlank { existing?.vendor.orEmpty() }
            val newOs = usefulOs.ifBlank { existing?.osHint.orEmpty() }
            val newType = if (usefulType != DeviceType.OTHER) usefulType else (existing?.deviceType ?: DeviceType.OTHER)
            val newCat = d.categoryId ?: existing?.categoryId
            val newModel = d.exactModel.trim().ifBlank { existing?.exactModel.orEmpty() }
            val newSource = if (d.exactModel.isNotBlank()) d.discoverySource.trim().ifBlank { existing?.discoverySource.orEmpty() } else existing?.discoverySource.orEmpty()

            if (newName.isNotBlank() || newVendor.isNotBlank() || newOs.isNotBlank() || newType != DeviceType.OTHER || newCat != null || newModel.isNotBlank()) {
                val next = KnownDeviceRecord(
                    mac = key,
                    name = newName,
                    vendor = newVendor,
                    deviceType = newType,
                    osHint = newOs,
                    categoryId = newCat,
                    lastSeenEpoch = nowEpoch,
                    exactModel = newModel,
                    discoverySource = newSource
                )
                if (existing == null ||
                    existing.name != next.name ||
                    existing.vendor != next.vendor ||
                    existing.deviceType != next.deviceType ||
                    existing.osHint != next.osHint ||
                    existing.categoryId != next.categoryId ||
                    existing.exactModel != next.exactModel ||
                    existing.discoverySource != next.discoverySource
                ) {
                    devices[key] = next
                    changed = true
                }
            }

            if (usefulVendor.isNotBlank() && !d.isRandomizedMac) {
                val oui = OuiOnlineLookup.normalizeOui6(key)
                if (oui != null) {
                    val existingVendor = vendors[oui]
                    if (existingVendor == null || (existingVendor.deviceType == DeviceType.OTHER && usefulType != DeviceType.OTHER)) {
                        vendors[oui] = KnownVendorRecord(
                            oui6 = oui,
                            vendor = usefulVendor,
                            deviceType = if (usefulType != DeviceType.OTHER) usefulType else (existingVendor?.deviceType ?: DeviceType.OTHER),
                            source = existingVendor?.source ?: "learned",
                            learnedEpoch = nowEpoch
                        )
                        changed = true
                    }
                }
            }
        }
        if (changed) persist()
    }

    private fun isPrivateVendorLabel(v: String): Boolean {
        val low = v.lowercase(Locale.US)
        return low.contains("private") || low.contains("random") || low.contains("عشوائي")
    }
}
