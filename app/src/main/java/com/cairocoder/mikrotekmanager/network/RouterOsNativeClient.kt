package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.DnsCacheEntry
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterHardwareIdentity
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
                    classId = m["class-id"].orEmpty().ifBlank { m["active-class-id"].orEmpty() },
                    clientId = m["client-id"].orEmpty().ifBlank { m["active-client-id"].orEmpty() },
                    server = m["server"].orEmpty()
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
                    srcAddressList = m["src-address-list"].orEmpty(),
                    dstAddressList = m["dst-address-list"].orEmpty(),
                    dynamic = m["dynamic"] == "true" || m["dynamic"] == "yes"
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

    override suspend fun setLeaseBlockAccess(leaseId: String, blockAccess: Boolean) = withContext(Dispatchers.IO) {
        val flag = if (blockAccess) "yes" else "no"
        withConnection { input, output ->
            execute(input, output, listOf("/ip/dhcp-server/lease/set", "=.id=$leaseId", "=block-access=$flag"))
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

    override suspend fun addAddressListEntryWithTimeout(
        list: String,
        address: String,
        comment: String,
        timeout: String
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/firewall/address-list/add",
                    "=list=$list",
                    "=address=$address",
                    "=comment=$comment",
                    "=timeout=$timeout"
                )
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
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val cmd = mutableListOf(
                "/ip/firewall/filter/add",
                "=chain=$chain",
                "=action=$action",
                "=src-mac-address=$srcMacAddress",
                "=time=$time",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) cmd.add("=place-before=$placeBeforeId")
            execute(input, output, cmd)
        }
        Unit
    }

    override suspend fun removeFirewallFilterRule(ruleId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/filter/remove", "=.id=$ruleId"))
        }
        Unit
    }

    override suspend fun getFirewallRawRules(): List<FirewallRule> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ip/firewall/raw/print")).map { row ->
                    FirewallRule(
                        id = row[".id"].orEmpty(),
                        chain = row["chain"].orEmpty(),
                        action = row["action"].orEmpty(),
                        comment = row["comment"].orEmpty(),
                        disabled = row["disabled"] == "true" || row["disabled"] == "yes",
                        srcAddress = row["src-address"].orEmpty(),
                        srcAddressList = row["src-address-list"].orEmpty(),
                        dstAddressList = row["dst-address-list"].orEmpty(),
                        protocol = row["protocol"].orEmpty(),
                        dstPort = row["dst-port"].orEmpty(),
                        tlsHost = row["tls-host"].orEmpty(),
                        connectionState = row["connection-state"].orEmpty(),
                        dynamic = row["dynamic"] == "true" || row["dynamic"] == "yes"
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun addFirewallRawDropAddressListRule(
        chain: String,
        listField: String,
        listName: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val baseCmd = listOf(
                "/ip/firewall/raw/add",
                "=chain=$chain",
                "=action=drop",
                "=$listField=$listName",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) {
                val placed = runCatching { execute(input, output, baseCmd + "=place-before=$placeBeforeId") }
                if (placed.isFailure) execute(input, output, baseCmd)
            } else {
                execute(input, output, baseCmd)
            }
        }
        Unit
    }

    override suspend fun removeFirewallRawRule(ruleId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/firewall/raw/remove", "=.id=$ruleId"))
        }
        Unit
    }

    override suspend fun addFirewallRawDropMacRule(
        chain: String,
        srcMacAddress: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val baseCmd = listOf(
                "/ip/firewall/raw/add",
                "=chain=$chain",
                "=action=drop",
                "=src-mac-address=${srcMacAddress.trim().uppercase()}",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) {
                val placed = runCatching { execute(input, output, baseCmd + "=place-before=$placeBeforeId") }
                if (placed.isFailure) execute(input, output, baseCmd)
            } else {
                execute(input, output, baseCmd)
            }
        }
        Unit
    }

    override suspend fun getIpv6FirewallRawRules(): List<FirewallRule> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ipv6/firewall/raw/print")).map { row ->
                    FirewallRule(
                        id = row[".id"].orEmpty(),
                        chain = row["chain"].orEmpty(),
                        action = row["action"].orEmpty(),
                        comment = row["comment"].orEmpty(),
                        disabled = row["disabled"] == "true" || row["disabled"] == "yes",
                        srcMacAddress = row["src-mac-address"].orEmpty().uppercase(),
                        dynamic = row["dynamic"] == "true" || row["dynamic"] == "yes"
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun addIpv6FirewallRawDropMacRule(
        chain: String,
        srcMacAddress: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                val baseCmd = listOf(
                    "/ipv6/firewall/raw/add",
                    "=chain=$chain",
                    "=action=drop",
                    "=src-mac-address=${srcMacAddress.trim().uppercase()}",
                    "=comment=$comment"
                )
                if (!placeBeforeId.isNullOrBlank()) {
                    val placed = runCatching { execute(input, output, baseCmd + "=place-before=$placeBeforeId") }
                    if (placed.isFailure) execute(input, output, baseCmd)
                } else {
                    execute(input, output, baseCmd)
                }
            }
        }
        Unit
    }

    override suspend fun removeIpv6FirewallRawRule(ruleId: String) = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ipv6/firewall/raw/remove", "=.id=$ruleId"))
            }
        }
        Unit
    }

    override suspend fun addFirewallFilterDropAddressListRule(
        listField: String,
        listName: String,
        comment: String,
        placeBeforeId: String?
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            val baseCmd = listOf(
                "/ip/firewall/filter/add",
                "=chain=forward",
                "=action=drop",
                "=$listField=$listName",
                "=comment=$comment"
            )
            if (!placeBeforeId.isNullOrBlank()) {
                val placed = runCatching { execute(input, output, baseCmd + "=place-before=$placeBeforeId") }
                if (placed.isFailure) execute(input, output, baseCmd)
            } else {
                execute(input, output, baseCmd)
            }
        }
        Unit
    }

    override suspend fun removeFirewallConnectionsForIp(ip: String): Int = withContext(Dispatchers.IO) {
        removeNativeConnections("/ip/firewall/connection", ip)
    }

    override suspend fun removeIpv6FirewallConnectionsForIp(ip: String): Int = withContext(Dispatchers.IO) {
        removeNativeConnections("/ipv6/firewall/connection", ip)
    }

    private fun removeNativeConnections(basePath: String, ip: String): Int {
        val target = ip.trim()
        if (target.isBlank()) return 0
        val prefix = "$target:"
        val bracketPrefix = "[$target]:"
        return runCatching {
            withConnection { input, output ->
                val rows = runCatching {
                    execute(
                        input, output,
                        listOf("$basePath/print", "=.proplist=.id,src-address,dst-address,reply-src-address,reply-dst-address")
                    )
                }.recoverCatching {
                    execute(input, output, listOf("$basePath/print"))
                }.getOrDefault(emptyList())

                val matchingIds = rows.mapNotNull { row ->
                    val id = row[".id"].orEmpty().trim()
                    if (id.isBlank()) return@mapNotNull null
                    val fields = listOf(
                        row["src-address"].orEmpty(),
                        row["dst-address"].orEmpty(),
                        row["reply-src-address"].orEmpty(),
                        row["reply-dst-address"].orEmpty()
                    )
                    if (fields.any { it == target || it.startsWith(prefix) || it.startsWith(bracketPrefix) }) id else null
                }
                var removed = 0
                for (chunk in matchingIds.chunked(40)) {
                    val batchOk = runCatching {
                        execute(input, output, listOf("$basePath/remove", "=numbers=${chunk.joinToString(",")}"))
                    }.isSuccess
                    if (batchOk) {
                        removed += chunk.size
                    } else {
                        for (id in chunk) {
                            if (runCatching { execute(input, output, listOf("$basePath/remove", "=.id=$id")) }.isSuccess) {
                                removed++
                            }
                        }
                    }
                }
                removed
            }
        }.getOrDefault(0)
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

    override suspend fun addHomeWideSafeDnsNatRule(
        srcSubnet: String,
        protocol: String,
        toAddress: String,
        comment: String,
        dstAddressNot: String
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/firewall/nat/add",
                    "=chain=dstnat",
                    "=src-address=$srcSubnet",
                    "=dst-address=$dstAddressNot",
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

    override suspend fun getTrafficFlowConfig(): Map<String, String> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ip/traffic-flow/print")).firstOrNull() ?: emptyMap()
            }
        }.getOrDefault(emptyMap())
    }

    override suspend fun setTrafficFlowConfig(
        enabled: Boolean,
        interfaces: String,
        activeTimeout: String,
        inactiveTimeout: String,
        cacheEntries: String
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/traffic-flow/set",
                    "=enabled=" + if (enabled) "yes" else "no",
                    "=interfaces=$interfaces",
                    "=active-flow-timeout=$activeTimeout",
                    "=inactive-flow-timeout=$inactiveTimeout",
                    "=cache-entries=$cacheEntries"
                )
            )
        }
        Unit
    }

    override suspend fun getTrafficFlowTargets(): List<Map<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                execute(input, output, listOf("/ip/traffic-flow/target/print"))
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun addTrafficFlowTarget(dstAddress: String, port: Int, version: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/traffic-flow/target/add",
                    "=dst-address=$dstAddress",
                    "=port=$port",
                    "=version=$version",
                    "=disabled=no"
                )
            )
        }
        Unit
    }

    override suspend fun updateTrafficFlowTarget(
        targetId: String,
        dstAddress: String,
        port: Int,
        version: String,
        disabled: Boolean
    ) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(
                input, output,
                listOf(
                    "/ip/traffic-flow/target/set",
                    "=.id=$targetId",
                    "=dst-address=$dstAddress",
                    "=port=$port",
                    "=version=$version",
                    "=disabled=" + if (disabled) "yes" else "no"
                )
            )
        }
        Unit
    }

    override suspend fun removeTrafficFlowTarget(targetId: String) = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            execute(input, output, listOf("/ip/traffic-flow/target/remove", "=.id=$targetId"))
        }
        Unit
    }

    override suspend fun getDnsCacheEntries(): List<DnsCacheEntry> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { input, output ->
                val seen = LinkedHashMap<String, String>()
                for (row in execute(input, output, listOf("/ip/dns/cache/print"))) {
                    val type = row["type"].orEmpty().uppercase()
                    if (type.isNotBlank() && type != "A") continue
                    val name = row["name"].orEmpty().trim().lowercase()
                    val ip = (row["data"] ?: row["address"]).orEmpty().trim()
                    if (name.isNotBlank() && ip.matches(Regex("""^\d+\.\d+\.\d+\.\d+$"""))) {
                        seen[ip] = name
                    }
                }
                seen.entries.map { DnsCacheEntry(domain = it.value, ip = it.key) }
            }
        }.getOrDefault(emptyList())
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

    override suspend fun getRouterHardwareIdentity(): RouterHardwareIdentity = withContext(Dispatchers.IO) {
        withConnection { input, output ->
            fun rows(cmd: String): List<Map<String, String>> =
                runCatching { execute(input, output, listOf(cmd)) }.getOrDefault(emptyList())
            val serial = rows("/system/routerboard/print").firstOrNull()?.get("serial-number").orEmpty().trim()
            val identity = rows("/system/identity/print").firstOrNull()?.get("name").orEmpty().trim()
            val publicAddr = rows("/ip/cloud/print").firstOrNull()?.get("public-address").orEmpty().trim()
            val ifaces = rows("/interface/print")
            fun macOf(m: Map<String, String>) = m["mac-address"].orEmpty().trim().uppercase()
            val mac = ifaces.firstOrNull { it["name"] == "bridge" && macOf(it).isNotBlank() }?.let(::macOf)
                ?: ifaces.firstOrNull { it["default-name"] == "ether1" && macOf(it).isNotBlank() }?.let(::macOf)
                ?: ifaces.firstOrNull { it["type"] == "ether" && macOf(it).isNotBlank() }?.let(::macOf)
                ?: ifaces.firstOrNull { macOf(it).isNotBlank() && !macOf(it).startsWith("00:00:00") }?.let(::macOf)
                ?: ""
            RouterHardwareIdentity(serial, mac, identity, publicAddr)
        }
    }

}
