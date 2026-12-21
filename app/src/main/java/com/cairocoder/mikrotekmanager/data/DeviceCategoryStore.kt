package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.util.AppLanguage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class DeviceCategory(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val colorHex: Long,
    val isBuiltIn: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val safeDnsAdultBlock: Boolean = false,
    val customBlockedDomains: Set<String> = emptySet()
) {
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) nameEn.ifBlank { nameAr } else nameAr.ifBlank { nameEn }

    val hasAnyRestriction: Boolean
        get() = blockedApps.isNotEmpty() || safeDnsAdultBlock || customBlockedDomains.isNotEmpty()
}

class DeviceCategoryStore(private val file: File) {

    companion object {
        const val ID_FAMILY = "family"
        const val ID_KIDS = "kids"
        const val ID_GUESTS = "guests"
        const val ID_FRIENDS = "friends"
        const val ID_SMART_HOME = "smart_home"

        val DEFAULT_CATEGORIES: List<DeviceCategory> = listOf(
            DeviceCategory(ID_FAMILY, "العائلة", "Family", 0xFF3B82F6L, isBuiltIn = true),
            DeviceCategory(ID_KIDS, "الأولاد", "Kids", 0xFFF59E0BL, isBuiltIn = true),
            DeviceCategory(ID_GUESTS, "الضيوف", "Guests", 0xFF8B5CF6L, isBuiltIn = true),
            DeviceCategory(ID_FRIENDS, "الأصدقاء", "Friends", 0xFF10B981L, isBuiltIn = true),
            DeviceCategory(ID_SMART_HOME, "أجهزة ذكية", "Smart Home", 0xFF06B6D4L, isBuiltIn = true)
        )

        val PALETTE_COLORS: List<Long> = listOf(
            0xFF3B82F6L,
            0xFFF59E0BL,
            0xFF8B5CF6L,
            0xFF10B981L,
            0xFF06B6D4L,
            0xFFEC4899L,
            0xFFEF4444L,
            0xFF6366F1L
        )
    }

    private val categories = LinkedHashMap<String, DeviceCategory>()
    private val deviceToCategory = LinkedHashMap<String, String>()
    private var loaded = false

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        if (!file.exists()) {
            seedDefaults()
            persist()
            return
        }
        runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val catArr = root.optJSONArray("categories")
            if (catArr != null) {
                for (i in 0 until catArr.length()) {
                    val o = catArr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    val apps = LinkedHashSet<String>()
                    val appsArr = o.optJSONArray("blockedApps")
                    if (appsArr != null) {
                        for (j in 0 until appsArr.length()) {
                            val a = appsArr.optString(j, "").trim()
                            if (a.isNotEmpty()) apps.add(a)
                        }
                    }
                    val domains = LinkedHashSet<String>()
                    val domArr = o.optJSONArray("customBlockedDomains")
                    if (domArr != null) {
                        for (j in 0 until domArr.length()) {
                            val d = domArr.optString(j, "").trim().lowercase(Locale.US)
                            if (d.isNotEmpty()) domains.add(d)
                        }
                    }
                    categories[id] = DeviceCategory(
                        id = id,
                        nameAr = o.optString("nameAr", id),
                        nameEn = o.optString("nameEn", id),
                        colorHex = o.optLong("colorHex", 0xFF3B82F6L),
                        isBuiltIn = o.optBoolean("isBuiltIn", false),
                        blockedApps = apps,
                        safeDnsAdultBlock = o.optBoolean("safeDnsAdultBlock", false),
                        customBlockedDomains = domains
                    )
                }
            }
            val mapObj = root.optJSONObject("deviceCategories")
            if (mapObj != null) {
                val keys = mapObj.keys()
                while (keys.hasNext()) {
                    val mac = keys.next().trim().uppercase(Locale.US)
                    val catId = mapObj.optString(mac, "").trim()
                    if (mac.isNotEmpty() && catId.isNotEmpty() && categories.containsKey(catId)) {
                        deviceToCategory[mac] = catId
                    }
                }
            }
        }
        if (categories.isEmpty()) {
            seedDefaults()
            persist()
        }
    }

    private fun seedDefaults() {
        categories.clear()
        for (c in DEFAULT_CATEGORIES) {
            categories[c.id] = c
        }
    }

    @Synchronized
    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            val catArr = JSONArray()
            for (c in categories.values) {
                val appsArr = JSONArray()
                c.blockedApps.forEach { appsArr.put(it) }
                val domArr = JSONArray()
                c.customBlockedDomains.forEach { domArr.put(it) }
                catArr.put(
                    JSONObject()
                        .put("id", c.id)
                        .put("nameAr", c.nameAr)
                        .put("nameEn", c.nameEn)
                        .put("colorHex", c.colorHex)
                        .put("isBuiltIn", c.isBuiltIn)
                        .put("blockedApps", appsArr)
                        .put("safeDnsAdultBlock", c.safeDnsAdultBlock)
                        .put("customBlockedDomains", domArr)
                )
            }
            val mapObj = JSONObject()
            for ((mac, catId) in deviceToCategory) {
                mapObj.put(mac, catId)
            }
            val root = JSONObject()
                .put("version", 1)
                .put("categories", catArr)
                .put("deviceCategories", mapObj)
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    @Synchronized
    fun getAll(): List<DeviceCategory> {
        ensureLoaded()
        return categories.values.toList()
    }

    @Synchronized
    fun getById(id: String): DeviceCategory? {
        ensureLoaded()
        return categories[id]
    }

    @Synchronized
    fun createCategory(
        nameAr: String,
        nameEn: String = nameAr,
        colorHex: Long = PALETTE_COLORS.first()
    ): DeviceCategory {
        ensureLoaded()
        val cleanAr = nameAr.trim().ifBlank { nameEn.trim().ifBlank { "مجموعة" } }
        val cleanEn = nameEn.trim().ifBlank { cleanAr }
        val slugBase = cleanEn.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "group" }
        var id = "custom_$slugBase"
        var suffix = 2
        while (categories.containsKey(id)) {
            id = "custom_${slugBase}_$suffix"
            suffix++
        }
        val created = DeviceCategory(
            id = id,
            nameAr = cleanAr,
            nameEn = cleanEn,
            colorHex = colorHex,
            isBuiltIn = false
        )
        categories[id] = created
        persist()
        return created
    }

    @Synchronized
    fun updateCategory(updated: DeviceCategory): Boolean {
        ensureLoaded()
        val existing = categories[updated.id] ?: return false
        val normalizedDomains = updated.customBlockedDomains
            .mapNotNull { SafeDnsAndWebBlock.normalizeDomain(it) }
            .toSet()
        categories[updated.id] = updated.copy(
            isBuiltIn = existing.isBuiltIn,
            nameAr = updated.nameAr.trim().ifBlank { existing.nameAr },
            nameEn = updated.nameEn.trim().ifBlank { existing.nameEn },
            customBlockedDomains = normalizedDomains
        )
        persist()
        return true
    }

    @Synchronized
    fun deleteCategory(id: String): Boolean {
        ensureLoaded()
        val existing = categories[id] ?: return false
        if (existing.isBuiltIn) return false
        categories.remove(id)
        val toRemove = deviceToCategory.filterValues { it == id }.keys.toList()
        toRemove.forEach { deviceToCategory.remove(it) }
        persist()
        return true
    }

    @Synchronized
    fun getDeviceCategoryMap(): Map<String, String> {
        ensureLoaded()
        return deviceToCategory.toMap()
    }

    @Synchronized
    fun assignDeviceToCategory(mac: String, categoryId: String?) {
        ensureLoaded()
        val key = mac.trim().uppercase(Locale.US)
        if (key.isEmpty()) return
        if (categoryId.isNullOrBlank()) {
            deviceToCategory.remove(key)
        } else if (categories.containsKey(categoryId)) {
            deviceToCategory[key] = categoryId
        }
        persist()
    }

    @Synchronized
    fun macsInCategory(categoryId: String): Set<String> {
        ensureLoaded()
        return deviceToCategory.filterValues { it == categoryId }.keys.toSet()
    }
}
