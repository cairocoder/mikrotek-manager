package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class RouterOsRestClient(
    private val host: String,
    private val port: Int,
    private val username: String,
    private val password: String,
    private val useTls: Boolean,
    timeoutSeconds: Long = 6L
) : MikroTikClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val authHeader = Credentials.basic(username, password)
    private val baseUrl: String
        get() {
            val scheme = if (useTls) "https" else "http"
            return "$scheme://$host:$port/rest"
        }

    private val httpClient: OkHttpClient = buildHttpClient(useTls, timeoutSeconds)

    override suspend fun getRouterInfo(): RouterInfo = withContext(Dispatchers.IO) {
        val resourceBody = request("GET", "/system/resource")
        val identityBody = runCatching { request("GET", "/system/identity") }.getOrNull()
        RouterOsRestParser.parseRouterInfo(resourceBody, identityBody)
    }

    override suspend fun getDhcpLeases(): List<DhcpLease> = withContext(Dispatchers.IO) {
        RouterOsRestParser.parseDhcpLeases(request("GET", "/ip/dhcp-server/lease"))
    }

    override suspend fun getAddressLists(): List<AddressListEntry> = withContext(Dispatchers.IO) {
        RouterOsRestParser.parseAddressList(request("GET", "/ip/firewall/address-list"))
    }

    override suspend fun getSimpleQueues(): List<SimpleQueueEntry> = withContext(Dispatchers.IO) {
        RouterOsRestParser.parseSimpleQueues(request("GET", "/queue/simple"))
    }

    override suspend fun getFirewallRules(): List<FirewallRule> = withContext(Dispatchers.IO) {
        RouterOsRestParser.parseFirewallRules(request("GET", "/ip/firewall/filter"))
    }

    override suspend fun getNeighbors(): List<NeighborEntry> = withContext(Dispatchers.IO) {
        runCatching {
            RouterOsRestParser.parseNeighbors(request("GET", "/ip/neighbor"))
        }.getOrDefault(emptyList())
    }

    override suspend fun getNatRules(): List<NatRule> = withContext(Dispatchers.IO) {
        runCatching {
            RouterOsRestParser.parseNatRules(request("GET", "/ip/firewall/nat"))
        }.getOrDefault(emptyList())
    }

    override suspend fun getRouterHealth(): Pair<Int?, String> = withContext(Dispatchers.IO) {
        runCatching {
            RouterOsRestParser.parseHealth(request("GET", "/system/health"))
        }.getOrDefault(null to "")
    }

    override suspend fun addSafeDnsNatRule(srcAddress: String, protocol: String, toAddress: String, comment: String) = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("chain", "dstnat")
            .put("src-address", srcAddress)
            .put("protocol", protocol)
            .put("dst-port", "53")
            .put("action", "dst-nat")
            .put("to-addresses", toAddress)
            .put("to-ports", "53")
            .put("comment", comment)
            .toString()
        request("PUT", "/ip/firewall/nat", body)
        Unit
    }

    override suspend fun removeNatRule(ruleId: String) = withContext(Dispatchers.IO) {
        request("DELETE", "/ip/firewall/nat/$ruleId")
        Unit
    }

    override suspend fun addDotDropRule(srcAddress: String, comment: String, placeBeforeId: String?) = withContext(Dispatchers.IO) {
        val obj = JSONObject()
            .put("chain", "forward")
            .put("action", "drop")
            .put("protocol", "tcp")
            .put("dst-port", "853")
            .put("src-address", srcAddress)
            .put("comment", comment)
        if (!placeBeforeId.isNullOrBlank()) obj.put("place-before", placeBeforeId)
        request("PUT", "/ip/firewall/filter", obj.toString())
        Unit
    }

    override suspend fun rebootRouter() = withContext(Dispatchers.IO) {
        runCatching { request("POST", "/system/reboot", "{}") }
        Unit
    }

    override suspend fun makeLeaseStatic(leaseId: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put(".id", leaseId).toString()
        request("POST", "/ip/dhcp-server/lease/make-static", body)
        Unit
    }

    override suspend fun updateLeaseComment(leaseId: String, comment: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("comment", comment).toString()
        request("PATCH", "/ip/dhcp-server/lease/$leaseId", body)
        Unit
    }

    override suspend fun addAddressListEntry(list: String, address: String, comment: String) = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("list", list)
            .put("address", address)
            .put("comment", comment)
            .toString()
        request("PUT", "/ip/firewall/address-list", body)
        Unit
    }

    override suspend fun removeAddressListEntry(entryId: String) = withContext(Dispatchers.IO) {
        request("DELETE", "/ip/firewall/address-list/$entryId")
        Unit
    }

    override suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String) =
        withContext(Dispatchers.IO) {
            val normalizedTarget = if (target.contains("/")) target else "$target/32"
            val body = JSONObject()
                .put("name", name)
                .put("target", normalizedTarget)
                .put("max-limit", maxLimit)
                .put("comment", comment)
                .toString()
            request("PUT", "/queue/simple", body)
            Unit
        }

    override suspend fun updateSimpleQueue(queueId: String, maxLimit: String?, comment: String?) =
        withContext(Dispatchers.IO) {
            val obj = JSONObject()
            if (maxLimit != null) obj.put("max-limit", maxLimit)
            if (comment != null) obj.put("comment", comment)
            request("PATCH", "/queue/simple/$queueId", obj.toString())
            Unit
        }

    override suspend fun resetSimpleQueueCounters(queueId: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put(".id", queueId).toString()
        request("POST", "/queue/simple/reset-counters", body)
        Unit
    }

    override suspend fun addAddressListEntryWithTimeout(list: String, address: String, comment: String, timeout: String) = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("list", list)
            .put("address", address)
            .put("comment", comment)
            .put("timeout", timeout)
            .toString()
        request("PUT", "/ip/firewall/address-list", body)
        Unit
    }

    override suspend fun addFirewallFilterRule(
        chain: String,
        action: String,
        srcMacAddress: String,
        time: String,
        comment: String
    ) = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("chain", chain)
            .put("action", action)
            .put("src-mac-address", srcMacAddress)
            .put("time", time)
            .put("comment", comment)
            .toString()
        request("PUT", "/ip/firewall/filter", body)
        Unit
    }

    override suspend fun removeFirewallFilterRule(ruleId: String) = withContext(Dispatchers.IO) {
        request("DELETE", "/ip/firewall/filter/$ruleId")
        Unit
    }

    override suspend fun addTlsAppBlockRule(
        srcAddress: String,
        tlsHost: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        val obj = JSONObject()
            .put("chain", "forward")
            .put("action", "drop")
            .put("protocol", "tcp")
            .put("dst-port", "443")
            .put("src-address", srcAddress)
            .put("tls-host", tlsHost)
            .put("comment", comment)
        if (!placeBeforeId.isNullOrBlank()) {
            val withPlace = JSONObject(obj.toString()).put("place-before", placeBeforeId)
            runCatching {
                request("POST", "/ip/firewall/filter/add", withPlace.toString())
            }.onFailure {
                request("PUT", "/ip/firewall/filter", obj.toString())
            }
        } else {
            request("PUT", "/ip/firewall/filter", obj.toString())
        }
        Unit
    }

    override suspend fun addQuicDropRule(
        srcAddress: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        val obj = JSONObject()
            .put("chain", "forward")
            .put("action", "drop")
            .put("protocol", "udp")
            .put("dst-port", "443")
            .put("src-address", srcAddress)
            .put("comment", comment)
        if (!placeBeforeId.isNullOrBlank()) {
            val withPlace = JSONObject(obj.toString()).put("place-before", placeBeforeId)
            runCatching {
                request("POST", "/ip/firewall/filter/add", withPlace.toString())
            }.onFailure {
                request("PUT", "/ip/firewall/filter", obj.toString())
            }
        } else {
            request("PUT", "/ip/firewall/filter", obj.toString())
        }
        Unit
    }

    override suspend fun ensureQuotaEnforcerScheduler(name: String, interval: String, scriptSource: String) = withContext(Dispatchers.IO) {
        val existingJson = runCatching { request("GET", "/system/scheduler") }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(existingJson) }.getOrDefault(org.json.JSONArray())
        var existingId = ""
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name") == name) {
                existingId = obj.optString(".id", "")
                break
            }
        }
        val payload = JSONObject()
            .put("name", name)
            .put("interval", interval)
            .put("on-event", scriptSource)
            .put("disabled", "false")
            .put("comment", "Mikrotek Manager Data Quota Enforcer")
            .toString()
        if (existingId.isNotBlank()) {
            request("PATCH", "/system/scheduler/$existingId", payload)
        } else {
            request("PUT", "/system/scheduler", payload)
        }
        Unit
    }

    override suspend fun getSystemScriptSource(name: String): String? = withContext(Dispatchers.IO) {
        val existingJson = runCatching { request("GET", "/system/script") }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(existingJson) }.getOrDefault(org.json.JSONArray())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name") == name) {
                return@withContext obj.optString("source", "")
            }
        }
        null
    }

    override suspend fun upsertSystemScript(name: String, source: String, comment: String) = withContext(Dispatchers.IO) {
        val existingJson = runCatching { request("GET", "/system/script") }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(existingJson) }.getOrDefault(org.json.JSONArray())
        var existingId = ""
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name") == name) {
                existingId = obj.optString(".id", "")
                break
            }
        }
        val payload = JSONObject()
            .put("name", name)
            .put("source", source)
            .put("comment", comment)
            .toString()
        if (existingId.isNotBlank()) {
            request("PATCH", "/system/script/$existingId", payload)
        } else {
            request("PUT", "/system/script", payload)
        }
        Unit
    }

    override suspend fun hasSystemScheduler(name: String): Boolean = withContext(Dispatchers.IO) {
        val existingJson = runCatching { request("GET", "/system/scheduler") }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(existingJson) }.getOrDefault(org.json.JSONArray())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name") == name && obj.optString("disabled", "false") != "true") {
                return@withContext true
            }
        }
        false
    }

    override suspend fun ensureSystemScheduler(name: String, interval: String, onEvent: String, comment: String) = withContext(Dispatchers.IO) {
        val existingJson = runCatching { request("GET", "/system/scheduler") }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(existingJson) }.getOrDefault(org.json.JSONArray())
        var existingId = ""
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name") == name) {
                existingId = obj.optString(".id", "")
                break
            }
        }
        val payload = JSONObject()
            .put("name", name)
            .put("interval", interval)
            .put("on-event", onEvent)
            .put("disabled", "false")
            .put("comment", comment)
            .toString()
        if (existingId.isNotBlank()) {
            request("PATCH", "/system/scheduler/$existingId", payload)
        } else {
            request("PUT", "/system/scheduler", payload)
        }
        Unit
    }

    override suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("disabled", if (disabled) "true" else "false").toString()
        request("PATCH", "/ip/firewall/filter/$ruleId", body)
        Unit
    }

    private fun request(method: String, path: String, jsonBody: String? = null): String {
        val builder = Request.Builder()
            .url(baseUrl + path)
            .header("Authorization", authHeader)
            .header("Accept", "application/json")

        val body = jsonBody?.toRequestBody(jsonMediaType)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            "POST" -> builder.post(body ?: "{}".toRequestBody(jsonMediaType))
            "PUT" -> builder.put(body ?: "{}".toRequestBody(jsonMediaType))
            "PATCH" -> builder.patch(body ?: "{}".toRequestBody(jsonMediaType))
            else -> throw IllegalArgumentException("Unsupported HTTP method: $method")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = try {
                    JSONObject(responseBody).optString("detail", response.message)
                } catch (_: Exception) {
                    response.message
                }
                throw IOException("RouterOS REST HTTP ${response.code}: $detail")
            }
            return responseBody
        }
    }

    companion object {
        private val sharedConnectionPool = ConnectionPool(5, 30, TimeUnit.SECONDS)

        fun evictAllConnectionPools() {
            runCatching { sharedConnectionPool.evictAll() }
        }

        private fun buildHttpClient(trustSelfSigned: Boolean, timeoutSeconds: Long): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectionPool(sharedConnectionPool)
                .retryOnConnectionFailure(true)
                .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds + 4L, TimeUnit.SECONDS)
                .writeTimeout(timeoutSeconds + 4L, TimeUnit.SECONDS)

            if (trustSelfSigned) {
                val trustAll = object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                }
                val sslContext = SSLContext.getInstance("TLS")
                sslContext.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
                builder.sslSocketFactory(sslContext.socketFactory, trustAll)
                builder.hostnameVerifier { _, _ -> true }
            }
            return builder.build()
        }
    }
}
