package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.data.DeviceModelCatalog
import com.cairocoder.mikrotekmanager.data.ModelMatch
import com.cairocoder.mikrotekmanager.model.DeviceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Lightweight, fail-safe online lookup for raw device model codes not present in the offline catalog
 * (e.g. brand-new SM-xxx / CPHxxx / RMXxxx / Xiaomi codes). Strict 2.5s timeout, cached permanently by caller.
 */
object ModelOnlineLookup {

    suspend fun lookupModelOnline(rawCode: String): ModelMatch? = withContext(Dispatchers.IO) {
        val code = rawCode.trim().uppercase(Locale.US)
        if (code.length < 4) return@withContext null

        // First check offline catalog
        DeviceModelCatalog.decodeAny(code)?.takeIf { it.isExactModel }?.let { return@withContext it }

        // Query Wikipedia OpenSearch (fast, clean JSON, no API key needed)
        val encoded = URLEncoder.encode(code, "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=3&format=json"
        val json = fetchJson(url, timeoutMs = 2500) ?: return@withContext null
        parseWikipediaOpenSearch(json, code)
    }

    fun parseWikipediaOpenSearch(json: String, rawCode: String): ModelMatch? {
        return runCatching {
            val arr = JSONArray(json)
            if (arr.length() < 2) return null
            val titles = arr.optJSONArray(1) ?: return null
            for (i in 0 until titles.length()) {
                val title = titles.optString(i, "").trim()
                if (title.isBlank()) continue
                if (isPlausibleDeviceTitle(title)) {
                    val decoded = DeviceModelCatalog.decodeAny(title)
                    if (decoded != null) return decoded.copy(isExactModel = true)
                    val vendor = inferVendor(title, rawCode)
                    val type = DeviceType.guessFromName(title)
                    return ModelMatch(
                        marketingName = title.take(60),
                        vendor = vendor,
                        deviceType = if (type != DeviceType.OTHER) type else inferTypeFromCode(rawCode),
                        isExactModel = true
                    )
                }
            }
            null
        }.getOrNull()
    }

    private fun isPlausibleDeviceTitle(title: String): Boolean {
        val low = title.lowercase(Locale.US)
        return listOf(
            "galaxy", "iphone", "ipad", "macbook", "redmi", "poco", "xiaomi",
            "oppo", "reno", "realme", "vivo", "huawei", "honor", "pixel",
            "oneplus", "nokia", "motorola", "playstation", "xbox", "bravia", "webos"
        ).any { low.contains(it) }
    }

    private fun inferVendor(title: String, rawCode: String): String {
        val low = title.lowercase(Locale.US)
        return when {
            low.contains("samsung") || low.contains("galaxy") || rawCode.startsWith("SM-") -> "Samsung"
            low.contains("iphone") || low.contains("ipad") || low.contains("mac") -> "Apple"
            low.contains("redmi") || low.contains("poco") || low.contains("xiaomi") -> "Xiaomi"
            low.contains("oppo") || low.contains("reno") || rawCode.startsWith("CPH") -> "OPPO"
            low.contains("realme") || rawCode.startsWith("RMX") -> "Realme"
            low.contains("vivo") || rawCode.startsWith("V2") -> "Vivo"
            low.contains("huawei") -> "Huawei"
            low.contains("honor") -> "Honor"
            low.contains("pixel") -> "Google"
            else -> ""
        }
    }

    private fun inferTypeFromCode(rawCode: String): DeviceType {
        val up = rawCode.uppercase(Locale.US)
        return when {
            up.startsWith("SM-X") || up.startsWith("SM-T") || up.startsWith("SM-P") -> DeviceType.TABLET
            up.startsWith("SM-R") -> DeviceType.IOT
            else -> DeviceType.PHONE
        }
    }

    private fun fetchJson(urlStr: String, timeoutMs: Int): String? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "MikroGuard/1.9 (Android)")
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}
