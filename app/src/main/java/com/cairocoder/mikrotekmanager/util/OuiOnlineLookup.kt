package com.cairocoder.mikrotekmanager.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

data class OuiCacheEntry(
    val vendor: String?,
    val fetchedAtEpoch: Long
)

/**
 * Persistent local JSON cache for online OUI (MAC prefix) lookups (`oui_cache_v1.json`).
 * Hits are cached permanently; misses are retried after 7 days.
 */
class OuiCacheStore(private val file: File) {

    companion object {
        const val MISS_RETRY_MS: Long = 7L * 24L * 60L * 60L * 1000L
    }

    private val lock = Any()
    private val entries = LinkedHashMap<String, OuiCacheEntry>()
    private var loaded = false

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        if (!file.exists()) return
        runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next().trim().uppercase(Locale.US)
                val obj = root.optJSONObject(key) ?: continue
                val vendor = if (obj.isNull("vendor")) null else obj.optString("vendor", "").ifBlank { null }
                val ts = obj.optLong("fetchedAtEpoch", 0L)
                if (key.length == 6) {
                    entries[key] = OuiCacheEntry(vendor = vendor, fetchedAtEpoch = ts)
                }
            }
        }
    }

    private fun persistLocked() {
        runCatching {
            file.parentFile?.mkdirs()
            val root = JSONObject()
            entries.forEach { (oui6, entry) ->
                val obj = JSONObject()
                    .put("vendor", entry.vendor ?: JSONObject.NULL)
                    .put("fetchedAtEpoch", entry.fetchedAtEpoch)
                root.put(oui6, obj)
            }
            file.writeText(root.toString())
        }
    }

    fun getEntry(oui6: String): OuiCacheEntry? = synchronized(lock) {
        ensureLoadedLocked()
        entries[oui6.trim().uppercase(Locale.US)]
    }

    fun shouldLookup(oui6: String, nowMillis: Long = System.currentTimeMillis()): Boolean = synchronized(lock) {
        ensureLoadedLocked()
        val key = oui6.trim().uppercase(Locale.US)
        if (key.length != 6) return@synchronized false
        val existing = entries[key] ?: return@synchronized true
        if (!existing.vendor.isNullOrBlank()) return@synchronized false
        (nowMillis - existing.fetchedAtEpoch) >= MISS_RETRY_MS
    }

    fun put(oui6: String, vendor: String?, nowMillis: Long = System.currentTimeMillis()) = synchronized(lock) {
        ensureLoadedLocked()
        val key = oui6.trim().uppercase(Locale.US)
        if (key.length != 6) return@synchronized
        val clean = vendor?.trim()?.ifBlank { null }
        entries[key] = OuiCacheEntry(vendor = clean, fetchedAtEpoch = nowMillis)
        persistLocked()
    }

    fun getAllKnownVendors(): Map<String, String> = synchronized(lock) {
        ensureLoadedLocked()
        val out = LinkedHashMap<String, String>()
        entries.forEach { (oui6, entry) ->
            val v = entry.vendor
            if (!v.isNullOrBlank()) out[oui6] = v
        }
        out
    }
}

object OuiOnlineLookup {

    private val HEX_REGEX = Regex("[^0-9A-Fa-f]")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    fun normalizeOui6(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        val hex = HEX_REGEX.replace(mac, "").uppercase(Locale.US)
        if (hex.length < 6) return null
        return hex.substring(0, 6)
    }

    fun parseMacLookupAppJson(json: String?): String? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            if (!obj.optBoolean("found", false)) return null
            val company = obj.optString("company", "").trim()
            company.ifBlank { null }
        }.getOrNull()
    }

    fun parseMacVendorsText(body: String?): String? {
        val text = body?.trim().orEmpty()
        if (text.isEmpty()) return null
        if (text.startsWith("{") || text.startsWith("<")) return null
        if (text.contains("not found", ignoreCase = true) || text.contains("errors", ignoreCase = true)) return null
        return text.take(120)
    }

    suspend fun lookupVendorOnline(mac: String): String? = withContext(Dispatchers.IO) {
        val oui6 = normalizeOui6(mac) ?: return@withContext null

        // Primary: api.maclookup.app
        val primary = runCatching {
            val req = Request.Builder()
                .url("https://api.maclookup.app/v2/macs/$oui6")
                .header("Accept", "application/json")
                .header("User-Agent", "MikroGuard/1.6.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseMacLookupAppJson(resp.body?.string())
            }
        }.getOrNull()
        if (!primary.isNullOrBlank()) return@withContext primary

        // Fallback: api.macvendors.com
        runCatching {
            val req = Request.Builder()
                .url("https://api.macvendors.com/$oui6")
                .header("User-Agent", "MikroGuard/1.6.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseMacVendorsText(resp.body?.string())
            }
        }.getOrNull()
    }

    /**
     * Performs gentle, rate-limited online OUI lookups for unknown, non-randomized MACs.
     * Returns newly discovered OUI6 -> vendor mappings (also persisted to [cache]).
     */
    suspend fun lookupBatch(
        macs: List<String>,
        cache: OuiCacheStore,
        maxPerCycle: Int = 3,
        delayMs: Long = 350L,
        forceRefresh: Boolean = false,
        fetcher: suspend (String) -> String? = ::lookupVendorOnline
    ): Map<String, String> {
        val candidates = LinkedHashMap<String, String>() // oui6 -> sample mac
        for (mac in macs) {
            if (DeviceIdentifier.isRandomizedMac(mac)) continue
            if (DeviceIdentifier.lookupVendor(mac) != null) continue
            val oui6 = normalizeOui6(mac) ?: continue
            if (!forceRefresh && !cache.shouldLookup(oui6)) continue
            if (!candidates.containsKey(oui6)) {
                candidates[oui6] = mac
            }
            if (candidates.size >= maxPerCycle) break
        }

        if (candidates.isEmpty()) return emptyMap()

        val discovered = LinkedHashMap<String, String>()
        var idx = 0
        for ((oui6, mac) in candidates) {
            if (idx > 0 && delayMs > 0L) delay(delayMs)
            idx++
            val vendor = runCatching { fetcher(mac) }.getOrNull()
            cache.put(oui6, vendor)
            if (!vendor.isNullOrBlank()) {
                discovered[oui6] = vendor
            }
        }
        return discovered
    }
}
