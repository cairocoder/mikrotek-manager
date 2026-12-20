package com.cairocoder.mikrotekmanager.vpn

import com.cairocoder.mikrotekmanager.model.RouterSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * 1-Tap In-App Auto-Setup for MikroTik RouterOS 7.x OpenVPN TCP 443 over REST API.
 * Runs idempotently on home Wi-Fi without disturbing any existing PPP secrets (e.g. vpn_user).
 */
class MikroTikVpnProvisioner(
    private val settings: RouterSettings
) {
    companion object {
        const val APP_VPN_USERNAME = "mikrotek_app_vpn"
        const val OVPN_POOL_NAME = "ovpn-pool"
        const val OVPN_PROFILE_NAME = "ovpn-profile"
        const val OVPN_LOCAL_IP = "10.10.20.1"
        const val OVPN_SUBNET = "10.10.20.0/24"
        const val OVPN_POOL_RANGES = "10.10.20.2-10.10.20.50"
        const val OVPN_PORT = 443
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val authHeader = Credentials.basic(settings.username, settings.password)
    private val baseUrl: String
        get() {
            val scheme = if (settings.useTls) "https" else "http"
            return "$scheme://${settings.localHost.trim()}:${settings.port}/rest"
        }

    private val httpClient: OkHttpClient = buildHttpClient(settings.useTls)

    suspend fun provision(onProgress: (String) -> Unit = {}): VpnAutoSetupResult = withContext(Dispatchers.IO) {
        if (settings.localHost.isBlank() || settings.password.isBlank()) {
            throw IllegalStateException("احفظ إعدادات الراوتر (IP وكلمة المرور) أولاً وأنت متصل بـ Wi-Fi البيت")
        }

        // 1. Enable & read IP Cloud DDNS
        onProgress("جاري قراءة وتفعيل MikroTik Cloud DDNS...")
        val ddnsHost = ensureCloudDdns()

        // 2. Detect WAN IP (for 1-line Port Forward hint)
        val wanIpHint = detectWanIp()

        // 3. Ensure IP Pool & PPP Profile
        onProgress("جاري تجهيز شبكة OpenVPN (10.10.20.0/24)...")
        ensureOvpnPool()
        ensureOvpnProfile()

        // 4. Ensure CA & Server Certificate, and export CA PEM
        onProgress("جاري تجهيز وقراءة شهادة الأمان (CA)...")
        val (caName, serverCertName) = ensureCertificates(ddnsHost)
        val caPem = exportCaCertificatePem(caName)

        // 5. Enable OpenVPN TCP 443 Server (require-client-certificate=no keeps existing cert clients working too)
        onProgress("جاري تفعيل سيرفر OpenVPN على بورت TCP 443...")
        configureOvpnServer(serverCertName)

        // 6. Ensure Firewall rules & API user subnet access
        onProgress("جاري تفعيل قواعد الفايروول وصلاحيات الاتصال...")
        ensureFirewallRules()
        ensureApiUserAllowsVpnSubnet()

        // 7. Create/Update dedicated strong random PPP secret (never touches vpn_user or other users)
        onProgress("جاري إنشاء حساب VPN مشفّر خاص بالتطبيق...")
        val vpnPassword = OvpnProfileBuilder.generateStrongPassword(24)
        upsertAppPppSecret(vpnPassword)

        val lanNetwork = OvpnProfileBuilder.deriveLanNetwork(settings.localHost)
        val profileContent = OvpnProfileBuilder.buildClientProfile(
            host = ddnsHost,
            port = OVPN_PORT,
            protocol = "tcp",
            lanSubnet = lanNetwork,
            vpnSubnet = "10.10.20.0",
            caPem = caPem
        )

        val vpnConfig = VpnConfig(
            setupMode = VpnSetupMode.AUTO_SETUP,
            profileContent = profileContent,
            profileName = "Auto: $ddnsHost",
            serverHost = ddnsHost,
            serverPort = OVPN_PORT,
            protocol = "tcp",
            username = APP_VPN_USERNAME,
            password = vpnPassword,
            caCertPem = caPem,
            autoConnectOnRemote = true,
            wanIpHint = wanIpHint,
            configuredAtMillis = System.currentTimeMillis()
        )

        VpnAutoSetupResult(
            ddnsHost = ddnsHost,
            wanIpHint = wanIpHint,
            vpnUsername = APP_VPN_USERNAME,
            caName = caName,
            serverCertName = serverCertName,
            config = vpnConfig
        )
    }

    private suspend fun ensureCloudDdns(): String {
        var cloud = JSONObject(request("GET", "/ip/cloud"))
        val enabled = cloud.optString("ddns-enabled", "false").equals("true", ignoreCase = true)
        var dnsName = cloud.optString("dns-name", "").trim()

        if (!enabled || dnsName.isBlank()) {
            request(
                "POST",
                "/ip/cloud/set",
                JSONObject()
                    .put("ddns-enabled", "yes")
                    .put("ddns-update-interval", "10m")
                    .toString()
            )
            runCatching { request("POST", "/ip/cloud/force-update", "{}") }
            repeat(6) {
                delay(1000L)
                cloud = JSONObject(request("GET", "/ip/cloud"))
                dnsName = cloud.optString("dns-name", "").trim()
                if (dnsName.isNotBlank()) return dnsName
            }
        }

        if (dnsName.isBlank()) {
            throw IOException("تعذر الحصول على عنوان MikroTik Cloud DDNS — تأكد من وصول الإنترنت للراوتر")
        }
        return dnsName
    }

    private fun detectWanIp(): String {
        // First try DHCP client (most common when MikroTik is behind ISP router like Vodafone/WE)
        val dhcpIp = runCatching {
            val arr = JSONArray(request("GET", "/ip/dhcp-client"))
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val status = obj.optString("status", "")
                val addr = obj.optString("address", "").substringBefore("/").trim()
                if (status.equals("bound", ignoreCase = true) && addr.isNotBlank()) {
                    return@runCatching addr
                }
            }
            ""
        }.getOrDefault("")
        if (dhcpIp.isNotBlank()) return dhcpIp

        // Fallback: inspect /ip/address for ether1 or non-LAN/non-VPN IP
        return runCatching {
            val arr = JSONArray(request("GET", "/ip/address"))
            val lanHost = settings.localHost.trim()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val iface = obj.optString("interface", "").lowercase()
                val addr = obj.optString("address", "").substringBefore("/").trim()
                if (addr.isNotBlank() && addr != lanHost && addr != OVPN_LOCAL_IP && (iface.contains("ether1") || iface.contains("wan"))) {
                    return@runCatching addr
                }
            }
            ""
        }.getOrDefault("")
    }

    private fun ensureOvpnPool() {
        val pools = JSONArray(request("GET", "/ip/pool"))
        for (i in 0 until pools.length()) {
            if (pools.getJSONObject(i).optString("name") == OVPN_POOL_NAME) return
        }
        request(
            "PUT",
            "/ip/pool",
            JSONObject()
                .put("name", OVPN_POOL_NAME)
                .put("ranges", OVPN_POOL_RANGES)
                .toString()
        )
    }

    private fun ensureOvpnProfile() {
        val profiles = JSONArray(request("GET", "/ppp/profile"))
        for (i in 0 until profiles.length()) {
            if (profiles.getJSONObject(i).optString("name") == OVPN_PROFILE_NAME) return
        }
        request(
            "PUT",
            "/ppp/profile",
            JSONObject()
                .put("name", OVPN_PROFILE_NAME)
                .put("local-address", OVPN_LOCAL_IP)
                .put("remote-address", OVPN_POOL_NAME)
                .put("use-encryption", "required")
                .toString()
        )
    }

    private suspend fun ensureCertificates(ddnsHost: String): Pair<String, String> {
        val certs = JSONArray(request("GET", "/certificate"))

        // Check if OVPN server already uses a valid server cert
        val ovpnServer = runCatching { JSONObject(request("GET", "/interface/ovpn-server/server")) }.getOrNull()
        val currentServerCert = ovpnServer?.optString("certificate", "")?.trim().orEmpty()
            .takeUnless { it.equals("none", ignoreCase = true) }
            .orEmpty()

        var existingCaName = ""
        var existingServerName = ""

        for (i in 0 until certs.length()) {
            val c = certs.getJSONObject(i)
            val name = c.optString("name", "")
            val isCa = c.optString("ca", "false").equals("true", ignoreCase = true) ||
                c.optString("authority", "false").equals("true", ignoreCase = true) ||
                c.optString("key-usage", "").contains("key-cert-sign", ignoreCase = true)

            if (isCa && (existingCaName.isBlank() || name.contains("ca", ignoreCase = true))) {
                existingCaName = name
            }
            if (currentServerCert.isNotBlank() && name == currentServerCert) {
                existingServerName = name
            } else if (!isCa && existingServerName.isBlank() &&
                (name.contains("server", ignoreCase = true) || c.optString("key-usage", "").contains("tls-server", ignoreCase = true))
            ) {
                existingServerName = name
            }
        }

        if (existingCaName.isBlank()) {
            existingCaName = "mikrotek-ca"
            request(
                "PUT",
                "/certificate",
                JSONObject()
                    .put("name", existingCaName)