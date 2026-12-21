package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry
import com.cairocoder.mikrotekmanager.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class RouterOsNativeClient(
    private val host: String,
    private val port: Int,
    private val username: String,
    private val password: String,
    private val useTls: Boolean,
    private val timeoutMs: Int = 5000
) : MikroTikClient {

    private fun <T> withConnection(block: (BufferedInputStream, BufferedOutputStream) -> T): T {
        val socket = openSocket()
        socket.use { sock ->
            sock.soTimeout = timeoutMs + 3000
            val input = BufferedInputStream(sock.getInputStream())
            val output = BufferedOutputStream(sock.getOutputStream())
            login(input, output)
            return block(input, output)
        }
    }

    private fun openSocket(): Socket {
        if (!useTls) {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), timeoutMs)
            return s
        }
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        val sslSocket = sslContext.socketFactory.createSocket()
        sslSocket.connect(InetSocketAddress(host, port), timeoutMs)
        return sslSocket
    }

    private fun login(input: BufferedInputStream, output: BufferedOutputStream) {
        RouterOsNativeProtocol.writeSentence(
            output,
            listOf("/login", "=name=$username", "=password=$password")
        )
        val reply = readCommandReplies(input)
        val retChallenge = reply.firstOrNull()?.get("ret")
        if (!retChallenge.isNullOrBlank()) {
            val response = RouterOsNativeProtocol.computeLegacyChallengeResponse(password, retChallenge)
            RouterOsNativeProtocol.writeSentence(
                output,
                listOf("/login", "=name=$username", "=response=$response")
            )
            readCommandReplies(input)
        }
    }

    private fun execute(
        input: BufferedInputStream,
        output: BufferedOutputStream,
        words: List<String>
    ): List<Map<String, String>> {
        RouterOsNativeProtocol.writeSentence(output, words)
        return readCommandReplies(input)
    }

    private fun readCommandReplies(input: BufferedInputStream): List<Map<String, String>> {
        val rows = mutableListOf<Map<String, String>>()
        var trapMessage: String? = null
        while (true) {
            val sentence = RouterOsNativeProtocol.readSentence(input)
            if (sentence.isEmpty()) continue
            val tag = sentence.first()
            val attrs = RouterOsNativeProtocol.parseAttributes(sentence)
            when (tag) {
                "!re" -> rows.add(attrs)
                "!trap", "!fatal" -> {
                    trapMessage = attrs["message"] ?: "RouterOS API error"
                    if (tag == "!fatal") throw IOException(trapMessage)
                }
                "!done" -> {
                    if (attrs.isNotEmpty() && rows.isEmpty()) {
                        rows.add(attrs)
                    }
                    if (trapMessage != null) throw IOException("RouterOS API: $trapMessage")
                    return rows
                }
            }
        }
    }

    override suspend fun getRouterInfo(): RouterInfo = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val res = execute(input, output, listOf("/system/resource/print")).firstOrNull().orEmpty()
            val id = runCatching { execute(input, output, listOf("/system/identity/print")).firstOrNull() }.getOrNull().orEmpty()
            RouterInfo(
                identity = id["name"] ?: "MikroTik",
                boardName = res["board-name"].orEmpty(),
                version = res["version"].orEmpty(),
                cpuLoad = res["cpu-load"]?.toIntOrNull() ?: 0,
                uptime = res["uptime"].orEmpty(),
                freeMemoryBytes = res["free-memory"]?.toLongOrNull() ?: 0L,
                totalMemoryBytes = res["total-memory"]?.toLongOrNull() ?: 0L
            )
        }
    }

    override suspend fun getDhcpLeases(): List<DhcpLease> = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/dhcp-server/lease/print")).mapNotNull { m ->
                val addr = (m["address"] ?: m["active-address"]).orEmpty().trim()
                if (addr.isEmpty()) return@mapNotNull null
                DhcpLease(
                    id = m[".id"].orEmpty(),
                    address = addr,
                    macAddress = (m["mac-address"] ?: m["active-mac-address"]).orEmpty().uppercase(),
                    hostName = m["host-name"].orEmpty().ifBlank { m["active-host-name"].orEmpty() },
                    comment = m["comment"].orEmpty(),
                    status = m["status"].orEmpty(),
                    dynamic = m["dynamic"] != "false",
                    lastSeen = m["last-seen"].orEmpty(),
                    disabled = m["disabled"] == "true",
                    classId = m["class-id"].orEmpty(),
                    clientId = m["client-id"].orEmpty()
                )
            }
        }
    }

    override suspend fun getAddressLists(): List<AddressListEntry> = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/address-list/print")).mapNotNull { m ->
                val addr = Formatters.normalizeIp(m["address"])
                if (addr.isEmpty()) return@mapNotNull null
                AddressListEntry(
                    id = m[".id"].orEmpty(),
                    list = m["list"].orEmpty(),
                    address = addr,
                    comment = m["comment"].orEmpty(),
                    disabled = m["disabled"] == "true",
                    timeout = m["timeout"].orEmpty(),
                    creationTime = m["creation-time"].orEmpty()
                )
            }
        }
    }

    override suspend fun getSimpleQueues(): List<SimpleQueueEntry> = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/queue/simple/print")).mapNotNull { m ->
                val target = Formatters.normalizeIp(m["target"])
                if (target.isEmpty()) return@mapNotNull null
                val (upBytes, downBytes) = Formatters.parseLongPair(m["bytes"])
                val (upRate, downRate) = Formatters.parseLongPair(m["rate"])
                SimpleQueueEntry(
                    id = m[".id"].orEmpty(),
                    name = m["name"].orEmpty(),
                    target = target,
                    uploadBytes = upBytes,
                    downloadBytes = downBytes,
                    uploadRateBps = upRate,
                    downloadRateBps = downRate,
                    maxLimit = m["max-limit"] ?: "0/0",
                    comment = m["comment"].orEmpty(),
                    disabled = m["disabled"] == "true"
                )
            }
        }
    }

    override suspend fun getFirewallRules(): List<FirewallRule> = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/filter/print")).map { m ->
                FirewallRule(
                    id = m[".id"].orEmpty(),
                    chain = m["chain"].orEmpty(),
                    action = m["action"].orEmpty(),
                    comment = m["comment"].orEmpty(),
                    disabled = m["disabled"] == "true",
                    srcMacAddress = m["src-mac-address"].orEmpty().uppercase(),
                    time = m["time"].orEmpty(),
                    srcAddress = Formatters.normalizeIp(m["src-address"]),
                    protocol = m["protocol"].orEmpty(),
                    dstPort = m["dst-port"].orEmpty(),
                    tlsHost = m["tls-host"].orEmpty(),
                    connectionState = m["connection-state"].orEmpty(),
                    srcAddressList = m["src-address-list"].orEmpty()
                )
            }
        }
    }

    override suspend fun getNeighbors(): List<NeighborEntry> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ip/neighbor/print")).mapNotNull { m ->
                    val mac = m["mac-address"].orEmpty().trim().uppercase()
                    val addr = Formatters.normalizeIp(m["address"] ?: m["address4"])
                    if (mac.isEmpty() && addr.isEmpty()) return@mapNotNull null
                    NeighborEntry(
                        macAddress = mac,
                        address = addr,
                        identity = m["identity"].orEmpty().trim(),
                        platform = m["platform"].orEmpty().trim(),
                        board = m["board"].orEmpty().trim()
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun makeLeaseStatic(leaseId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/dhcp-server/lease/make-static", "=.id=$leaseId"))
        }
        Unit
    }

    override suspend fun updateLeaseComment(leaseId: String, comment: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/dhcp-server/lease/set", "=.id=$leaseId", "=comment=$comment"))
        }
        Unit
    }

    override suspend fun addAddressListEntry(list: String, address: String, comment: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf("/ip/firewall/address-list/add", "=list=$list", "=address=$address", "=comment=$comment")
            )
        }
        Unit
    }

    override suspend fun removeAddressListEntry(entryId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/address-list/remove", "=.id=$entryId"))
        }
        Unit
    }

    override suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String) =
        withContext(Dispatchers.IO) {
            val normalizedTarget = if (target.contains("/")) target else "$target/32"
            withConnection { input, output ->
                execute(
                    input, output,
                    listOf(
                        "/queue/simple/add",
                        "=name=$name",
                        "=target=$normalizedTarget",
                        "=max-limit=$maxLimit",
                        "=comment=$comment"
                    )
                )
            }
            Unit
        }

    override suspend fun updateSimpleQueue(queueId: String, maxLimit: String?, comment: String?) =
        withContext(Dispatchers.IO) {
            val cmd = mutableListOf("/queue/simple/set", "=.id=$queueId")
            if (maxLimit != null) cmd.add("=max-limit=$maxLimit")
            if (comment != null) cmd.add("=comment=$comment")
            withConnection { input, output -> execute(input, output, cmd) }
            Unit
        }

    override suspend fun resetSimpleQueueCounters(queueId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/queue/simple/reset-counters", "=.id=$queueId"))
        }
        Unit
    }

    override suspend fun getSystemScriptSource(name: String): String? = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val rows = execute(input, output, listOf("/system/script/print"))
            rows.firstOrNull { it["name"] == name }?.get("source")
        }
    }

    override suspend fun upsertSystemScript(name: String, source: String, comment: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val rows = execute(input, output, listOf("/system/script/print"))
            val existingId = rows.firstOrNull { it["name"] == name }?.get(".id").orEmpty()
            if (existingId.isNotBlank()) {
                execute(
                    input, output,
                    listOf("/system/script/set", "=.id=$existingId", "=source=$source", "=comment=$comment")
                )
            } else {
                execute(
                    input, output,
                    listOf("/system/script/add", "=name=$name", "=source=$source", "=comment=$comment")
                )
            }
        }
        Unit
    }

    override suspend fun hasSystemScheduler(name: String): Boolean = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val rows = execute(input, output, listOf("/system/scheduler/print"))
            rows.any { it["name"] == name && it["disabled"] != "true" && it["disabled"] != "yes" }
        }
    }

    override suspend fun ensureSystemScheduler(name: String, interval: String, onEvent: String, comment: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val rows = execute(input, output, listOf("/system/scheduler/print"))
            val existingId = rows.firstOrNull { it["name"] == name }?.get(".id").orEmpty()
            if (existingId.isNotBlank()) {
                execute(
                    input, output,
                    listOf(
                        "/system/scheduler/set",
                        "=.id=$existingId",
                        "=interval=$interval",
                        "=on-event=$onEvent",
                        "=disabled=no",
                        "=comment=$comment"
                    )
                )
            } else {
                execute(
                    input, output,
                    listOf(
                        "/system/scheduler/add",
                        "=name=$name",
                        "=interval=$interval",
                        "=on-event=$onEvent",
                        "=disabled=no",
                        "=comment=$comment"
                    )
                )
            }
        }
        Unit
    }

    override suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean) = withContext(Dispatchers.IO) {
        val flag = if (disabled) "yes" else "no"
        withConnection { input, output ->
            execute(
                input, output,
                listOf("/ip/firewall/filter/set", "=.id=$ruleId", "=disabled=$flag")
            )
        }
        Unit
    }

    override suspend fun addFirewallFilterRule(
        chain: String,
        action: String,
        srcMacAddress: String,
        time: String,
        comment: String
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/firewall/filter/add",
                    "=chain=$chain",
                    "=action=$action",
                    "=src-mac-address=$srcMacAddress",
                    "=time=$time",
                    "=comment=$comment"
                )
            )
        }
        Unit
    }

    override suspend fun removeFirewallFilterRule(ruleId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/filter/remove", "=.id=$ruleId"))
        }
        Unit
    }

    override suspend fun addTlsAppBlockRule(
        srcAddress: String,
        tlsHost: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val cmd = mutableListOf(
                "/ip/firewall/filter/add",
                "=chain=forward",
                "=action=drop",
                "=protocol=tcp",
                "=dst-port=443",
                "=src-address=$srcAddress",
                "=tls-host=$tlsHost",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) cmd.add("=place-before=$placeBeforeId")
            execute(input, output, cmd)
        }
        Unit
    }

    override suspend fun addQuicDropRule(
        srcAddress: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val cmd = mutableListOf(
                "/ip/firewall/filter/add",
                "=chain=forward",
                "=action=drop",
                "=protocol=udp",
                "=dst-port=443",
                "=src-address=$srcAddress",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) cmd.add("=place-before=$placeBeforeId")
            execute(input, output, cmd)
        }
        Unit
    }

    override suspend fun getNatRules(): List<NatRule> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ip/firewall/nat/print")).map { row ->
                    NatRule(
                        id = row[".id"].orEmpty(),
                        chain = row["chain"].orEmpty(),
                        action = row["action"].orEmpty(),
                        srcAddress = Formatters.normalizeIp(row["src-address"].orEmpty()),
                        protocol = row["protocol"].orEmpty(),
                        dstPort = row["dst-port"].orEmpty(),
                        toAddresses = row["to-addresses"].orEmpty(),
                        toPorts = row["to-ports"].orEmpty(),
                        comment = row["comment"].orEmpty(),
                        disabled = row["disabled"] == "true" || row["disabled"] == "yes"
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun addSafeDnsNatRule(srcAddress: String, protocol: String, toAddress: String, comment: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/firewall/nat/add",
                    "=chain=dstnat",
                    "=src-address=$srcAddress",
                    "=protocol=$protocol",
                    "=dst-port=53",
                    "=action=dst-nat",
                    "=to-addresses=$toAddress",
                    "=to-ports=53",
                    "=comment=$comment"
                )
            )
        }
        Unit
    }

    override suspend fun removeNatRule(ruleId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/nat/remove", "=.id=$ruleId"))
        }
        Unit
    }

    override suspend fun addDotDropRule(srcAddress: String, comment: String, placeBeforeId: String?) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val cmd = mutableListOf(
                "/ip/firewall/filter/add",
                "=chain=forward",
                "=action=drop",
                "=protocol=tcp",
                "=dst-port=853",
                "=src-address=$srcAddress",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) cmd.add("=place-before=$placeBeforeId")
            execute(input, output, cmd)
        }
        Unit
    }

    override suspend fun getRouterHealth(): Pair<Int?, String> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                val rows = execute(input, output, listOf("/system/health/print"))
                var temp: Int? = null
                var volt = ""
                for (r in rows) {
                    val name = r["name"].orEmpty().lowercase()
                    val v = r["value"].orEmpty()
                    if (name.contains("temp") && temp == null) {
                        temp = v.filter { it.isDigit() || it == '-' }.toIntOrNull()
                    } else if (name.contains("volt") && volt.isBlank()) {
                        volt = v
                    }
                    if (temp == null && r["temperature"] != null) {
                        temp = r["temperature"]?.filter { it.isDigit() || it == '-' }?.toIntOrNull()
                    }
                    if (volt.isBlank() && r["voltage"] != null) {
                        volt = r["voltage"].orEmpty()
                    }
                }
                temp to volt
            }
        }.getOrDefault(null to "")
    }

    override suspend fun rebootRouter() = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/system/reboot"))
            }
        }
        Unit
    }
}
