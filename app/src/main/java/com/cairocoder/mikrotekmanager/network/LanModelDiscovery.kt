package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.data.DeviceModelCatalog
import com.cairocoder.mikrotekmanager.model.DeviceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class LanDiscoveredDevice(
    val ip: String,
    val exactModel: String,
    val vendor: String = "",
    val deviceType: DeviceType = DeviceType.OTHER,
    val source: String,
    val rawFriendlyName: String = ""
)

/**
 * Fast, non-blocking, fail-safe LAN device model fingerprinting engine.
 * Combines SSDP/UPnP, mDNS/Bonjour (_device-info, _airplay, _companion-link, _googlecast, _hap, _smb),
 * NetBIOS NBSTAT (UDP 137), and Reverse DNS.
 */
object LanModelDiscovery {

    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val MDNS_ADDR = "224.0.0.251"
    private const val MDNS_PORT = 5353

    private val MDNS_SERVICES = listOf(
        "_device-info._tcp.local",
        "_airplay._tcp.local",
        "_companion-link._tcp.local",
        "_googlecast._tcp.local",
        "_hap._tcp.local",
        "_smb._tcp.local"
    )

    suspend fun discoverOnLan(
        targetIps: List<String> = emptyList()
    ): Map<String, LanDiscoveredDevice> = withContext(Dispatchers.IO) {
        val merged = ConcurrentHashMap<String, LanDiscoveredDevice>()

        fun putBest(candidate: LanDiscoveredDevice?) {
            if (candidate == null || candidate.ip.isBlank() || candidate.exactModel.isBlank()) return
            merged.compute(candidate.ip) { _, existing ->
                if (existing == null) candidate
                else if (sourcePriority(candidate.source) > sourcePriority(existing.source)) candidate
                else existing
            }
        }

        coroutineScope {
            val ssdpDeferred = async { runCatching { discoverSsdp() }.getOrDefault(emptyList()) }
            val mdnsDeferred = async { runCatching { discoverMdns() }.getOrDefault(emptyList()) }
            val nbDeferred = async {
                if (targetIps.isEmpty()) emptyList()
                else runCatching { discoverNetBiosAndRdns(targetIps.distinct().take(24)) }.getOrDefault(emptyList())
            }

            val all = ssdpDeferred.await() + mdnsDeferred.await() + nbDeferred.await()
            for (item in all) putBest(item)
        }

        merged.toMap()
    }

    private fun sourcePriority(source: String): Int = when (source) {
        "mDNS" -> 4
        "UPnP" -> 3
        "NetBIOS" -> 2
        "rDNS" -> 1
        else -> 0
    }

    // --- Pure Testable Parsers ---

    fun parseSsdpDeviceXml(xml: String, ip: String = ""): LanDiscoveredDevice? {
        if (xml.isBlank()) return null
        val friendlyName = extractXmlTag(xml, "friendlyName")
        val manufacturer = extractXmlTag(xml, "manufacturer")
        val modelName = extractXmlTag(xml, "modelName")
        val modelNumber = extractXmlTag(xml, "modelNumber")

        // Try decoding exact model from modelNumber, modelName, friendlyName in order
        for (candidate in listOf(modelNumber, modelName, friendlyName)) {
            if (candidate.isNotBlank()) {
                val decoded = DeviceModelCatalog.decodeAny(candidate)
                if (decoded != null && decoded.isExactModel) {
                    return LanDiscoveredDevice(
                        ip = ip,
                        exactModel = decoded.marketingName,
                        vendor = decoded.vendor.ifBlank { cleanManufacturer(manufacturer) },
                        deviceType = decoded.deviceType,
                        source = "UPnP",
                        rawFriendlyName = friendlyName
                    )
                }
            }
        }

        val cleanMfr = cleanManufacturer(manufacturer)
        val combined = when {
            modelName.isNotBlank() && cleanMfr.isNotBlank() && !modelName.contains(cleanMfr, ignoreCase = true) ->
                "$cleanMfr $modelName"
            modelName.isNotBlank() -> modelName
            friendlyName.isNotBlank() && cleanMfr.isNotBlank() && !friendlyName.contains(cleanMfr, ignoreCase = true) ->
                "$cleanMfr $friendlyName"
            friendlyName.isNotBlank() -> friendlyName
            modelNumber.isNotBlank() && cleanMfr.isNotBlank() -> "$cleanMfr $modelNumber"
            else -> ""
        }.trim()

        if (combined.isBlank()) return null
        val guessedType = DeviceModelCatalog.decodeAny(combined)?.deviceType
            ?: DeviceType.guessFromName("$combined $friendlyName $cleanMfr")

        return LanDiscoveredDevice(
            ip = ip,
            exactModel = combined.take(60),
            vendor = cleanMfr,
            deviceType = guessedType,
            source = "UPnP",
            rawFriendlyName = friendlyName
        )
    }

    fun parseMdnsTxtRecords(
        txtPairs: Map<String, String>,
        instanceName: String = "",
        ip: String = ""
    ): LanDiscoveredDevice? {
        val lowerMap = txtPairs.entries.associate { it.key.lowercase(Locale.US) to it.value.trim() }
        val modelCode = lowerMap["model"] ?: lowerMap["am"] ?: ""
        val md = lowerMap["md"] ?: "" // Google Cast model description e.g. "Chromecast" / "Nest Hub"
        val fn = lowerMap["fn"] ?: "" // Friendly name e.g. "Living Room TV"
        val ty = lowerMap["ty"] ?: "" // Printer / AirPrint type

        // 1. Check Apple/Samsung/Other hardware code in model= or am=
        if (modelCode.isNotBlank()) {
            val decoded = DeviceModelCatalog.decodeAny(modelCode)
            if (decoded != null) {
                return LanDiscoveredDevice(
                    ip = ip,
                    exactModel = decoded.marketingName,
                    vendor = decoded.vendor,
                    deviceType = decoded.deviceType,
                    source = "mDNS",
                    rawFriendlyName = fn.ifBlank { instanceName }
                )
            }
        }

        // 2. Check Google Cast md= + fn=
        if (md.isNotBlank()) {
            val decoded = DeviceModelCatalog.decodeAny(md)
            val display = when {
                decoded != null && fn.isNotBlank() && !fn.equals(decoded.marketingName, ignoreCase = true) ->
                    "${decoded.marketingName} ($fn)"
                decoded != null -> decoded.marketingName
                fn.isNotBlank() && !fn.equals(md, ignoreCase = true) -> "$md ($fn)"
                else -> md
            }
            val type = decoded?.deviceType ?: DeviceType.guessFromName("$md $fn")
            return LanDiscoveredDevice(
                ip = ip,
                exactModel = display.take(60),
                vendor = decoded?.vendor.orEmpty().ifBlank { if (md.contains("chromecast", true) || md.contains("nest", true)) "Google" else "" },
                deviceType = if (type != DeviceType.OTHER) type else DeviceType.TV,
                source = "mDNS",
                rawFriendlyName = fn
            )
        }

        // 3. Check AirPrint ty=
        if (ty.isNotBlank()) {
            val decoded = DeviceModelCatalog.decodeAny(ty)
            return LanDiscoveredDevice(
                ip = ip,
                exactModel = decoded?.marketingName ?: ty.take(60),
                vendor = decoded?.vendor.orEmpty(),
                deviceType = decoded?.deviceType ?: DeviceType.IOT,
                source = "mDNS",
                rawFriendlyName = fn
            )
        }

        // 4. Check fn= or instanceName
        val fallbackName = fn.ifBlank { instanceName }.trim()
        if (fallbackName.isNotBlank()) {
            val decoded = DeviceModelCatalog.decodeAny(fallbackName)
            if (decoded != null) {
                return LanDiscoveredDevice(
                    ip = ip,
                    exactModel = decoded.marketingName,
                    vendor = decoded.vendor,
                    deviceType = decoded.deviceType,
                    source = "mDNS",
                    rawFriendlyName = fallbackName
                )
            }
            if (fn.isNotBlank()) {
                return LanDiscoveredDevice(
                    ip = ip,
                    exactModel = fn.take(60),
                    vendor = "",
                    deviceType = DeviceType.guessFromName(fn),
                    source = "mDNS",
                    rawFriendlyName = fn
                )
            }
        }

        return null
    }

    // --- Active SSDP / UPnP Discovery ---

    private suspend fun discoverSsdp(): List<LanDiscoveredDevice> = coroutineScope {
        val locationByIp = LinkedHashMap<String, String>()
        val socket = DatagramSocket()
        try {
            socket.soTimeout = 450
            val msearch = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 1\r\n" +
                    "ST: ssdp:all\r\n\r\n"
                ).toByteArray(Charsets.US_ASCII)
            val dest = InetAddress.getByName(SSDP_ADDR)
            socket.send(DatagramPacket(msearch, msearch.size, dest, SSDP_PORT))

            val deadline = System.currentTimeMillis() + 1600L
            val buf = ByteArray(2048)
            while (System.currentTimeMillis() < deadline && locationByIp.size < 25) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(pkt)
                    val ip = pkt.address?.hostAddress.orEmpty()
                    if (ip.isBlank() || locationByIp.containsKey(ip)) continue
                    val resp = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val loc = resp.lineSequence()
                        .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                        ?.substringAfter(':')
                        ?.trim()
                    if (!loc.isNullOrBlank() && (loc.startsWith("http://") || loc.startsWith("https://"))) {
                        locationByIp[ip] = loc
                    }
                } catch (_: Exception) {
                    // timeout slice, continue until deadline
                }
            }
        } finally {
            runCatching { socket.close() }
        }

        locationByIp.entries.map { (ip, locUrl) ->
            async(Dispatchers.IO) {
                runCatching {
                    val xml = fetchBoundedText(locUrl, timeoutMs = 1500, maxBytes = 65536)
                    if (xml != null) parseSsdpDeviceXml(xml, ip) else null
                }.getOrNull()
            }
        }.awaitAll().filterNotNull()
    }

    // --- Active mDNS / Bonjour Discovery ---

    private fun discoverMdns(): List<LanDiscoveredDevice> {
        val results = mutableListOf<LanDiscoveredDevice>()
        val socket = MulticastSocket()
        try {
            socket.soTimeout = 400
            socket.timeToLive = 2
            val group = InetAddress.getByName(MDNS_ADDR)

            for (service in MDNS_SERVICES) {
                val query = buildMdnsPtrQuery(service)
                runCatching {
                    socket.send(DatagramPacket(query, query.size, group, MDNS_PORT))
                }
            }

            val deadline = System.currentTimeMillis() + 1600L
            val buf = ByteArray(4096)
            val txtByIp = LinkedHashMap<String, MutableMap<String, String>>()
            val instanceByIp = LinkedHashMap<String, String>()

            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(pkt)
                    val senderIp = pkt.address?.hostAddress.orEmpty()
                    if (senderIp.isBlank()) continue
                    val parsed = parseDnsPacket(pkt.data, pkt.length)
                    if (parsed.txtPairs.isNotEmpty()) {
                        txtByIp.getOrPut(senderIp) { LinkedHashMap() }.putAll(parsed.txtPairs)
                    }
                    if (parsed.instanceName.isNotBlank() && !instanceByIp.containsKey(senderIp)) {
                        instanceByIp[senderIp] = parsed.instanceName
                    }
                } catch (_: Exception) {
                    // slice timeout
                }
            }

            val allIps = (txtByIp.keys + instanceByIp.keys).distinct()
            for (ip in allIps) {
                val txt = txtByIp[ip].orEmpty()
                val inst = instanceByIp[ip].orEmpty()
                parseMdnsTxtRecords(txt, inst, ip)?.let { results.add(it) }
            }
        } finally {
            runCatching { socket.close() }
        }
        return results
    }

    // --- NetBIOS NBSTAT (UDP 137) + Reverse DNS ---

    private suspend fun discoverNetBiosAndRdns(ips: List<String>): List<LanDiscoveredDevice> = coroutineScope {
        ips.chunked(8).flatMap { batch ->
            batch.map { ip ->
                async(Dispatchers.IO) {
                    val nbName = runCatching { queryNetBiosName(ip, timeoutMs = 650) }.getOrNull()
                    if (!nbName.isNullOrBlank()) {
                        val decoded = DeviceModelCatalog.decodeAny(nbName)
                        return@async LanDiscoveredDevice(
                            ip = ip,
                            exactModel = decoded?.marketingName ?: nbName,
                            vendor = decoded?.vendor.orEmpty(),
                            deviceType = decoded?.deviceType ?: DeviceType.guessFromName(nbName),
                            source = "NetBIOS",
                            rawFriendlyName = nbName
                        )
                    }
                    val rdns = runCatching {
                        val addr = InetAddress.getByName(ip)
                        val host = addr.canonicalHostName
                        if (host.isNullOrBlank() || host == ip) null else DeviceModelCatalog.cleanNoise(host)
                    }.getOrNull()
                    if (!rdns.isNullOrBlank()) {
                        val decoded = DeviceModelCatalog.decodeAny(rdns)
                        return@async LanDiscoveredDevice(
                            ip = ip,
                            exactModel = decoded?.marketingName ?: rdns,
                            vendor = decoded?.vendor.orEmpty(),
                            deviceType = decoded?.deviceType ?: DeviceType.guessFromName(rdns),
                            source = "rDNS",
                            rawFriendlyName = rdns
                        )
                    }
                    null
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun queryNetBiosName(ip: String, timeoutMs: Int): String? {
        val socket = DatagramSocket()
        return try {
            socket.soTimeout = timeoutMs
            // Standard NBSTAT wildcard query packet (50 bytes)
            val request = byteArrayOf(
                0x13, 0x37, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                0x20, 0x43, 0x4B, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x00, 0x00, 0x21,
                0x00, 0x01
            )
            socket.send(DatagramPacket(request, request.size, InetSocketAddress(ip, 137)))
            val buf = ByteArray(1024)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            if (resp.length < 57) return null
            val numNames = resp.data[56].toInt() and 0xFF
            var offset = 57
            for (i in 0 until numNames) {
                if (offset + 18 > resp.length) break
                val name = String(resp.data, offset, 15, Charsets.US_ASCII).trim()
                val suffix = resp.data[offset + 15].toInt() and 0xFF
                val flags = ((resp.data[offset + 16].toInt() and 0xFF) shl 8) or (resp.data[offset + 17].toInt() and 0xFF)
                val isGroup = (flags and 0x8000) != 0
                if (!isGroup && (suffix == 0x00 || suffix == 0x20) && name.isNotBlank() && !name.startsWith("MSBROWSE")) {
                    return name
                }
                offset += 18
            }
            null
        } finally {
            runCatching { socket.close() }
        }
    }

    // --- Minimal DNS / mDNS Packet Helpers ---

    private data class ParsedMdns(
        val instanceName: String = "",
        val txtPairs: Map<String, String> = emptyMap()
    )

    private fun buildMdnsPtrQuery(serviceName: String): ByteArray {
        val out = ByteArrayOutputStream()
        // Header: ID=0, Flags=0, QDCOUNT=1, ANCOUNT=0, NSCOUNT=0, ARCOUNT=0
        out.write(byteArrayOf(0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        for (label in serviceName.split('.')) {
            val bytes = label.toByteArray(Charsets.UTF_8)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        // QTYPE = PTR (12), QCLASS = IN (1)
        out.write(byteArrayOf(0, 12, 0, 1))
        return out.toByteArray()
    }

    private fun parseDnsPacket(data: ByteArray, length: Int): ParsedMdns {
        if (length < 12) return ParsedMdns()
        val qdCount = readU16(data, 4)
        val anCount = readU16(data, 6)
        val nsCount = readU16(data, 8)
        val arCount = readU16(data, 10)
        var pos = 12

        // Skip questions
        for (i in 0 until qdCount) {
            pos = skipDnsName(data, length, pos)
            if (pos < 0 || pos + 4 > length) return ParsedMdns()
            pos += 4
        }

        val txtPairs = LinkedHashMap<String, String>()
        var instanceName = ""
        val totalRr = anCount + nsCount + arCount
        for (i in 0 until totalRr) {
            if (pos >= length) break
            val (rrName, nextPos) = readDnsName(data, length, pos)
            if (nextPos < 0 || nextPos + 10 > length) break
            val rType = readU16(data, nextPos)
            val rdLength = readU16(data, nextPos + 8)
            val rdataStart = nextPos + 10
            if (rdataStart + rdLength > length) break

            if (rType == 16) { // TXT
                var p = rdataStart
                val end = rdataStart + rdLength
                while (p < end) {
                    val segLen = data[p].toInt() and 0xFF
                    p++
                    if (segLen == 0 || p + segLen > end) break
                    val entry = String(data, p, segLen, Charsets.UTF_8)
                    val eq = entry.indexOf('=')
                    if (eq > 0) {
                        val k = entry.substring(0, eq).trim()
                        val v = entry.substring(eq + 1).trim()
                        if (k.isNotEmpty() && v.isNotEmpty()) txtPairs[k] = v
                    }
                    p += segLen
                }
                if (instanceName.isBlank() && rrName.contains("._")) {
                    instanceName = rrName.substringBefore("._").trim()
                }
            } else if (rType == 12) { // PTR
                val (ptrTarget, _) = readDnsName(data, length, rdataStart)
                if (instanceName.isBlank() && ptrTarget.contains("._")) {
                    instanceName = ptrTarget.substringBefore("._").trim()
                }
            }

            pos = rdataStart + rdLength
        }
        return ParsedMdns(instanceName = instanceName, txtPairs = txtPairs)
    }

    private fun readU16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun skipDnsName(data: ByteArray, length: Int, start: Int): Int {
        var pos = start
        var steps = 0
        while (pos < length && steps < 128) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) return pos + 1
            if ((len and 0xC0) == 0xC0) return pos + 2
            pos += 1 + len
            steps++
        }
        return -1
    }

    private fun readDnsName(data: ByteArray, length: Int, start: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var pos = start
        var endPos = -1
        var jumped = false
        var steps = 0
        while (pos < length && steps < 128) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endPos = pos + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (pos + 1 >= length) return "" to -1
                if (!jumped) endPos = pos + 2
                pos = ((len and 0x3F) shl 8) or (data[pos + 1].toInt() and 0xFF)
                jumped = true
                steps++
                continue
            }
            pos++
            if (pos + len > length) return "" to -1
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(data, pos, len, Charsets.UTF_8))
            pos += len
            steps++
        }
        return sb.toString() to (if (endPos >= 0) endPos else pos)
    }

    private fun fetchBoundedText(urlStr: String, timeoutMs: Int, maxBytes: Int): String? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = false
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(2048)
                var total = 0
                while (total < maxBytes) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    val take = minOf(n, maxBytes - total)
                    out.write(buf, 0, take)
                    total += take
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun extractXmlTag(xml: String, tag: String): String {
        val regex = Regex("""(?is)<(?:[a-z0-9_-]+:)?$tag\b[^>]*>(.*?)</(?:[a-z0-9_-]+:)?$tag>""")
        val raw = regex.find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return raw
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun cleanManufacturer(mfr: String): String {
        return mfr
            .replace(Regex("""(?i),?\s*(electronics|corporation|corp\.?|inc\.?|co\.?\s*,?\s*ltd\.?|limited|llc|gmbh)\b.*"""), "")
            .trim()
            .take(28)
    }
}
