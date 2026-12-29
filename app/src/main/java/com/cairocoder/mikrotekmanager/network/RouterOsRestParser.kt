package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.util.Formatters
import org.json.JSONArray
import org.json.JSONObject

object RouterOsRestParser {

    fun parseRouterInfo(resourceJson: String, identityJson: String? = null): RouterInfo {
        val obj = JSONObject(resourceJson)
        val identityName = try {
            if (!identityJson.isNullOrBlank()) JSONObject(identityJson).optString("name", "MikroTik") else "MikroTik"
        } catch (_: Exception) {
            "MikroTik"
        }
        return RouterInfo(
            identity = identityName,
            boardName = obj.optString("board-name", ""),
            version = obj.optString("version", ""),
            cpuLoad = obj.optString("cpu-load", "0").toIntOrNull() ?: obj.optInt("cpu-load", 0),
            uptime = obj.optString("uptime", ""),
            freeMemoryBytes = obj.optString("free-memory", "0").toLongOrNull() ?: obj.optLong("free-memory", 0L),
            totalMemoryBytes = obj.optString("total-memory", "0").toLongOrNull() ?: obj.optLong("total-memory", 0L)
        )
    }

    fun parseDhcpLeases(json: String): List<DhcpLease> {
        val array = JSONArray(json)
        val result = ArrayList<DhcpLease>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val address = o.optString("address", o.optString("active-address", "")).trim()
            if (address.isEmpty()) continue
            result.add(
                DhcpLease(
                    id = o.optString(".id", ""),
                    address = address,
                    macAddress = o.optString("mac-address", o.optString("active-mac-address", "")).uppercase(),
                    hostName = o.optString("host-name", "").ifBlank { o.optString("active-host-name", "") },
                    comment = o.optString("comment", ""),
                    status = o.optString("status", ""),
                    dynamic = parseBool(o, "dynamic", true),
                    lastSeen = o.optString("last-seen", ""),
                    disabled = parseBool(o, "disabled", false),
                    classId = o.optString("class-id", "").ifBlank { o.optString("active-class-id", "") },
                    clientId = o.optString("client-id", "").ifBlank { o.optString("active-client-id", "") },
                    server = o.optString("server", "")
                )
            )
        }
        return result
    }

    fun parseAddressList(json: String): List<AddressListEntry> {
        val array = JSONArray(json)
        val result = ArrayList<AddressListEntry>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val address = Formatters.normalizeIp(o.optString("address", ""))
            if (address.isEmpty()) continue
            result.add(
                AddressListEntry(
                    id = o.optString(".id", ""),
                    list = o.optString("list", ""),
                    address = address,
                    comment = o.optString("comment", ""),
                    disabled = parseBool(o, "disabled", false),
                    timeout = o.optString("timeout", ""),
                    creationTime = o.optString("creation-time", "")
                )
            )
        }
        return result
    }

    fun parseSimpleQueues(json: String): List<SimpleQueueEntry> {
        val array = JSONArray(json)
        val result = ArrayList<SimpleQueueEntry>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val target = Formatters.normalizeIp(o.optString("target", ""))
            if (target.isEmpty()) continue
            val (upBytes, downBytes) = Formatters.parseLongPair(o.optString("bytes", "0/0"))
            val (upRate, downRate) = Formatters.parseLongPair(o.optString("rate", "0/0"))
            result.add(
                SimpleQueueEntry(
                    id = o.optString(".id", ""),
                    name = o.optString("name", ""),
                    target = target,
                    uploadBytes = upBytes,
                    downloadBytes = downBytes,
                    uploadRateBps = upRate,
                    downloadRateBps = downRate,
                    maxLimit = o.optString("max-limit", "0/0"),
                    comment = o.optString("comment", ""),
                    disabled = parseBool(o, "disabled", false)
                )
            )
        }
        return result
    }

    fun parseFirewallRules(json: String): List<FirewallRule> {
        val array = JSONArray(json)
        val result = ArrayList<FirewallRule>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            result.add(
                FirewallRule(
                    id = o.optString(".id", ""),
                    chain = o.optString("chain", ""),
                    action = o.optString("action", ""),
                    comment = o.optString("comment", ""),
                    disabled = parseBool(o, "disabled", false),
                    srcMacAddress = o.optString("src-mac-address", "").uppercase(),
                    time = o.optString("time", ""),
                    srcAddress = Formatters.normalizeIp(o.optString("src-address", "")),
                    protocol = o.optString("protocol", ""),
                    dstPort = o.optString("dst-port", ""),
                    tlsHost = o.optString("tls-host", ""),
                    connectionState = o.optString("connection-state", ""),
                    srcAddressList = o.optString("src-address-list", ""),
                    dstAddressList = o.optString("dst-address-list", ""),
                    dynamic = parseBool(o, "dynamic", false)
                )
            )
        }
        return result
    }

    fun parseNeighbors(json: String): List<NeighborEntry> {
        val array = JSONArray(json)
        val result = ArrayList<NeighborEntry>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val mac = o.optString("mac-address", "").trim().uppercase()
            val addr = Formatters.normalizeIp(o.optString("address", o.optString("address4", "")))
            if (mac.isEmpty() && addr.isEmpty()) continue
            result.add(
                NeighborEntry(
                    macAddress = mac,
                    address = addr,
                    identity = o.optString("identity", "").trim(),
                    platform = o.optString("platform", "").trim(),
                    board = o.optString("board", "").trim()
                )
            )
        }
        return result
    }

    fun parseNatRules(json: String): List<NatRule> {
        val array = JSONArray(json)
        val result = ArrayList<NatRule>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            result.add(
                NatRule(
                    id = o.optString(".id", ""),
                    chain = o.optString("chain", ""),
                    action = o.optString("action", ""),
                    srcAddress = Formatters.normalizeIp(o.optString("src-address", "")),
                    protocol = o.optString("protocol", ""),
                    dstPort = o.optString("dst-port", ""),
                    toAddresses = o.optString("to-addresses", ""),
                    toPorts = o.optString("to-ports", ""),
                    comment = o.optString("comment", ""),
                    disabled = parseBool(o, "disabled", false)
                )
            )
        }
        return result
    }

    fun parseHealth(json: String): Pair<Int?, String> {
        var temp: Int? = null
        var volt = ""
        val trimmed = json.trim()
        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").lowercase()
                val value = o.optString("value", "").trim()
                if (name.contains("temp") && temp == null) {
                    temp = value.filter { it.isDigit() || it == '-' }.toIntOrNull()
                } else if (name.contains("volt") && volt.isBlank()) {
                    volt = value
                }
            }
        } else if (trimmed.startsWith("{")) {
            val o = JSONObject(trimmed)
            val tRaw = o.optString("temperature", o.optString("cpu-temperature", "")).trim()
            temp = tRaw.filter { it.isDigit() || it == '-' }.toIntOrNull()
            volt = o.optString("voltage", "").trim()
        }
        return temp to volt
    }

    private fun parseBool(obj: JSONObject, key: String, default: Boolean): Boolean {
        val raw = obj.opt(key) ?: return default
        return when (raw) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true) || raw.equals("yes", ignoreCase = true)
            else -> default
        }
    }
}
