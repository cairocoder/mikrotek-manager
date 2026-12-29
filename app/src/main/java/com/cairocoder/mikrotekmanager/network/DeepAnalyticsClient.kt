package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AppUsageSession
import com.cairocoder.mikrotekmanager.model.CloudRouterRegistration
import com.cairocoder.mikrotekmanager.model.CollectorStatus
import com.cairocoder.mikrotekmanager.model.DeepDeviceSummary
import com.cairocoder.mikrotekmanager.model.DeviceAppUsage
import com.cairocoder.mikrotekmanager.model.DeviceCategoryBreakdown
import com.cairocoder.mikrotekmanager.model.DeviceCategoryUsage
import com.cairocoder.mikrotekmanager.model.DnsCacheEntry
import com.cairocoder.mikrotekmanager.model.HourlyTrafficPoint
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class DeepAnalyticsClient(
    private val httpClient: OkHttpClient = defaultClient
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun getCollectorStatus(baseUrl: String, token: String): CollectorStatus =
        withContext(Dispatchers.IO) {
            val body = executeGet(baseUrl, token, "/api/v1/analytics/collector-status")
            parseCollectorStatus(body)
        }

    suspend fun pushDnsMap(
        baseUrl: String,
        token: String,
        dnsEntries: List<DnsCacheEntry>,
        devices: List<NetworkDevice>,
        routerWanIp: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        val payload = buildDnsMapPayload(dnsEntries, devices, routerWanIp)
        executePost(baseUrl, token, "/api/v1/analytics/dns-map", payload)
        true
    }

    suspend fun getDevices(
        baseUrl: String,
        token: String,
        fromEpoch: Long,
        toEpoch: Long
    ): List<DeepDeviceSummary> = withContext(Dispatchers.IO) {
        val body = executeGet(baseUrl, token, "/api/v1/analytics/devices?from=$fromEpoch&to=$toEpoch")
        parseDeepDevices(body)
    }

    suspend fun getDeviceCategories(
        baseUrl: String,
        token: String,
        device: String,
        fromEpoch: Long,
        toEpoch: Long
    ): DeviceCategoryBreakdown = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(device, "UTF-8")
        val body = executeGet(
            baseUrl,
            token,
            "/api/v1/analytics/device/categories?device=$enc&from=$fromEpoch&to=$toEpoch"
        )
        parseCategoryBreakdown(body)
    }

    suspend fun getDeviceApps(
        baseUrl: String,
        token: String,
        device: String,
        category: String,
        fromEpoch: Long,
        toEpoch: Long
    ): List<DeviceAppUsage> = withContext(Dispatchers.IO) {
        val encDev = URLEncoder.encode(device, "UTF-8")
        val encCat = URLEncoder.encode(category, "UTF-8")
        val body = executeGet(
            baseUrl,
            token,
            "/api/v1/analytics/device/apps?device=$encDev&category=$encCat&from=$fromEpoch&to=$toEpoch"
        )
        parseDeviceApps(body)
    }

    suspend fun getDeviceSessions(
        baseUrl: String,
        token: String,
        device: String,
        appName: String,
        fromEpoch: Long,
        toEpoch: Long
    ): List<AppUsageSession> = withContext(Dispatchers.IO) {
        val encDev = URLEncoder.encode(device, "UTF-8")
        val encApp = URLEncoder.encode(appName, "UTF-8")
        val body = executeGet(
            baseUrl,
            token,
            "/api/v1/analytics/device/sessions?device=$encDev&app=$encApp&from=$fromEpoch&to=$toEpoch"
        )
        parseAppSessions(body)
    }

    /**
     * v2.0.2 zero-config: registers this router with the MikroGuard cloud and receives a
     * per-router Bearer token. Public endpoint — no token is sent.
     */
    suspend fun registerRouter(
        baseUrl: String,
        routerId: String,
        routerName: String,
        routerWanIp: String
    ): CloudRouterRegistration = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val payload = buildRegisterPayload(routerId, routerName, routerWanIp)
        val req = Request.Builder()
            .url(cleanBase + "/api/v1/analytics/register")
            .header("Accept", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw CloudHttpException(resp.code, "Cloud register HTTP " + resp.code + ": " + resp.message)
            }
            parseRegistration(text)
        }
    }

    private fun executeGet(baseUrl: String, token: String, path: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val req = Request.Builder()
            .url(cleanBase + path)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw CloudHttpException(resp.code, "Cloud Analytics HTTP " + resp.code + ": " + resp.message)
            }
            return text
        }
    }

    private fun executePost(baseUrl: String, token: String, path: String, jsonBody: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val req = Request.Builder()
            .url(cleanBase + path)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/json")
            .post(jsonBody.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw CloudHttpException(resp.code, "Cloud Analytics HTTP " + resp.code + ": " + resp.message)
            }
            return text
        }
    }

    companion object {
        private val defaultClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun buildDnsMapPayload(
            dnsEntries: List<DnsCacheEntry>,
            devices: List<NetworkDevice>,
            routerWanIp: String = ""
        ): String {
            val dnsArr = JSONArray()
            dnsEntries.take(500).forEach { entry ->
                if (entry.ip.isNotBlank() && entry.domain.isNotBlank()) {
                    dnsArr.put(
                        JSONObject()
                            .put("ip", entry.ip.trim())
                            .put("domain", entry.domain.trim())
                    )
                }
            }
            val devArr = JSONArray()
            devices.forEach { d ->
                if (d.ip.isNotBlank() && d.macAddress.isNotBlank()) {
                    devArr.put(
                        JSONObject()
                            .put("ip", d.ip.trim())
                            .put("mac", d.macAddress.trim())
                            .put("name", d.displayName.trim())
                    )
                }
            }
            val obj = JSONObject()
                .put("dns", dnsArr)
                .put("devices", devArr)
            if (routerWanIp.isNotBlank()) obj.put("routerWanIp", routerWanIp.trim())
            return obj.toString()
        }

        fun buildRegisterPayload(routerId: String, routerName: String, routerWanIp: String): String =
            JSONObject()
                .put("routerId", routerId.trim())
                .put("routerName", routerName.trim())
                .put("routerWanIp", routerWanIp.trim())
                .toString()

        fun parseRegistration(json: String): CloudRouterRegistration {
            val obj = JSONObject(json)
            val token = obj.optString("token", "").trim()
            if (token.isBlank()) throw IOException("Cloud register response missing token")
            return CloudRouterRegistration(
                ok = obj.optBoolean("ok", false),
                routerId = obj.optString("routerId", ""),
                token = token,
                routerWanIp = obj.optString("routerWanIp", ""),
                collectorHost = obj.optString("collectorHost", "").ifBlank { "91.229.245.170" },
                collectorPort = obj.optInt("collectorPort", 2055)
            )
        }

        /** True when the failure is an HTTP 401 from the cloud (token missing/rotated/revoked). */
        fun isUnauthorized(error: Throwable?): Boolean {
            var e = error
            while (e != null) {
                if (e is CloudHttpException && e.code == 401) return true
                if (e is IOException && e.message?.contains("HTTP 401") == true) return true
                e = e.cause
            }
            return false
        }

        fun parseCollectorStatus(json: String): CollectorStatus {
            val obj = JSONObject(json)
            return CollectorStatus(
                ok = obj.optBoolean("ok", false),
                running = obj.optBoolean("running", false),
                port = obj.optInt("port", 2055),
                packetsReceived = obj.optLong("packetsReceived", 0L),
                flowsProcessed = obj.optLong("flowsProcessed", 0L),
                lastPacketAt = obj.optLong("lastPacketAt", 0L),
                lastRouterIp = obj.optString("lastRouterIp", ""),
                totalSessions = obj.optLong("totalSessions", 0L),
                dnsEntries = obj.optLong("dnsEntries", 0L)
            )
        }

        fun parseDeepDevices(json: String): List<DeepDeviceSummary> {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("devices") ?: return emptyList()
            val out = ArrayList<DeepDeviceSummary>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                out.add(
                    DeepDeviceSummary(
                        deviceIp = item.optString("deviceIp", ""),
                        deviceMac = item.optString("deviceMac", ""),
                        deviceName = item.optString("deviceName", ""),
                        bytesDown = item.optLong("bytesDown", 0L),
                        bytesUp = item.optLong("bytesUp", 0L),
                        totalBytes = item.optLong("totalBytes", 0L),
                        durationSec = item.optLong("durationSec", 0L),
                        sessionCount = item.optInt("sessionCount", 0),
                        topCategory = item.optString("topCategory", "other"),
                        topApp = item.optString("topApp", "")
                    )
                )
            }
            return out
        }

        fun parseCategoryBreakdown(json: String): DeviceCategoryBreakdown {
            val obj = JSONObject(json)
            val hourlyArr = obj.optJSONArray("hourly")
            val hourly = ArrayList<HourlyTrafficPoint>(hourlyArr?.length() ?: 0)
            if (hourlyArr != null) {
                for (i in 0 until hourlyArr.length()) {
                    val h = hourlyArr.optJSONObject(i) ?: continue
                    hourly.add(
                        HourlyTrafficPoint(
                            hourEpoch = h.optLong("hourEpoch", 0L),
                            bytesDown = h.optLong("bytesDown", 0L),
                            bytesUp = h.optLong("bytesUp", 0L),
                            durationSec = h.optLong("durationSec", 0L)
                        )
                    )
                }
            }
            val catsArr = obj.optJSONArray("categories")
            val categories = ArrayList<DeviceCategoryUsage>(catsArr?.length() ?: 0)
            if (catsArr != null) {
                for (i in 0 until catsArr.length()) {
                    val c = catsArr.optJSONObject(i) ?: continue
                    categories.add(
                        DeviceCategoryUsage(
                            category = c.optString("category", "other"),
                            bytesDown = c.optLong("bytesDown", 0L),
                            bytesUp = c.optLong("bytesUp", 0L),
                            totalBytes = c.optLong("totalBytes", 0L),
                            durationSec = c.optLong("durationSec", 0L),
                            appCount = c.optInt("appCount", 0),
                            sessionCount = c.optInt("sessionCount", 0)
                        )
                    )
                }
            }
            return DeviceCategoryBreakdown(
                device = obj.optString("device", ""),
                fromEpoch = obj.optLong("from", 0L),
                toEpoch = obj.optLong("to", 0L),
                totalBytesDown = obj.optLong("totalBytesDown", 0L),
                totalBytesUp = obj.optLong("totalBytesUp", 0L),
                totalBytes = obj.optLong("totalBytes", 0L),
                totalDurationSec = obj.optLong("totalDurationSec", 0L),
                totalSessions = obj.optInt("totalSessions", 0),
                hourly = hourly,
                categories = categories
            )
        }

        fun parseDeviceApps(json: String): List<DeviceAppUsage> {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("apps") ?: return emptyList()
            val out = ArrayList<DeviceAppUsage>(arr.length())
            for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val domArr = a.optJSONArray("topDomains")
                val doms = ArrayList<String>(domArr?.length() ?: 0)
                if (domArr != null) {
                    for (j in 0 until domArr.length()) {
                        val d = domArr.optString(j, "")
                        if (d.isNotBlank()) doms.add(d)
                    }
                }
                out.add(
                    DeviceAppUsage(
                        appName = a.optString("appName", ""),
                        category = a.optString("category", "other"),
                        bytesDown = a.optLong("bytesDown", 0L),
                        bytesUp = a.optLong("bytesUp", 0L),
                        totalBytes = a.optLong("totalBytes", 0L),
                        durationSec = a.optLong("durationSec", 0L),
                        sessionCount = a.optInt("sessionCount", 0),
                        topDomains = doms,
                        lastActiveAt = a.optLong("lastActiveAt", 0L)
                    )
                )
            }
            return out
        }

        fun parseAppSessions(json: String): List<AppUsageSession> {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("sessions") ?: return emptyList()
            val out = ArrayList<AppUsageSession>(arr.length())
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                out.add(
                    AppUsageSession(
                        id = s.optLong("id", 0L),
                        appName = s.optString("appName", ""),
                        category = s.optString("category", "other"),
                        domain = s.optString("domain", ""),
                        startedAt = s.optLong("startedAt", 0L),
                        endedAt = s.optLong("endedAt", 0L),
                        durationSec = s.optLong("durationSec", 0L),
                        bytesDown = s.optLong("bytesDown", 0L),
                        bytesUp = s.optLong("bytesUp", 0L),
                        totalBytes = s.optLong("totalBytes", 0L)
                    )
                )
            }
            return out
        }
    }
}

/** HTTP error from the MikroGuard cloud API, carrying the status code. */
class CloudHttpException(val code: Int, message: String) : IOException(message)
