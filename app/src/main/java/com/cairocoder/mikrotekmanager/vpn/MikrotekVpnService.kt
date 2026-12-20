package com.cairocoder.mikrotekmanager.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.IpPrefix
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.cairocoder.mikrotekmanager.MainActivity
import net.openvpn.ovpn3.ClientAPI_Config
import net.openvpn.ovpn3.ClientAPI_Event
import net.openvpn.ovpn3.ClientAPI_LogInfo
import net.openvpn.ovpn3.ClientAPI_OpenVPNClient
import net.openvpn.ovpn3.ClientAPI_ProvideCreds
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean

class MikrotekVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.cairocoder.mikrotekmanager.vpn.START"
        const val ACTION_STOP = "com.cairocoder.mikrotekmanager.vpn.STOP"

        const val EXTRA_PROFILE = "extra_profile"
        const val EXTRA_USERNAME = "extra_username"
        const val EXTRA_PASSWORD = "extra_password"
        const val EXTRA_SERVER_LABEL = "extra_server_label"

        private const val CHANNEL_ID = "mikrotek_vpn_channel"
        private const val NOTIFICATION_ID = 44301

        @Volatile
        private var nativeLoaded = false

        private fun ensureNativeLoaded(): Boolean {
            if (nativeLoaded) return true
            return runCatching {
                System.loadLibrary("ovpn3")
                nativeLoaded = true
                true
            }.getOrElse { err ->
                VpnEngineManager.updateError("تعذر تحميل مكتبة OpenVPN الأصلية: ${err.message}")
                false
            }
        }
    }

    private var vpnThread: Thread? = null
    private var activeClient: Ovpn3Runner? = null
    private val stopping = AtomicBoolean(false)
    private var serverLabel: String = ""

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopConnection()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val profile = intent.getStringExtra(EXTRA_PROFILE).orEmpty()
                val username = intent.getStringExtra(EXTRA_USERNAME).orEmpty()
                val password = intent.getStringExtra(EXTRA_PASSWORD).orEmpty()
                serverLabel = intent.getStringExtra(EXTRA_SERVER_LABEL).orEmpty()

                if (profile.isBlank()) {
                    VpnEngineManager.updateError("إعدادات VPN فارغة")
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundCompat("جاري الاتصال بالـ VPN...", serverLabel)
                startConnection(profile, username, password)
                return START_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startConnection(profile: String, username: String, password: String) {
        stopConnection()
        stopping.set(false)

        if (!ensureNativeLoaded()) {
            stopSelf()
            return
        }

        VpnEngineManager.updateState(VpnConnectionState.CONNECTING)

        val runner = Ovpn3Runner(
            service = this,
            profileContent = profile,
            vpnUsername = username,
            vpnPassword = password
        )
        activeClient = runner

        vpnThread = Thread({
            try {
                runner.runSession()
            } catch (t: Throwable) {
                if (!stopping.get()) {
                    VpnEngineManager.updateError("خطأ في محرك OpenVPN: ${t.message ?: t.javaClass.simpleName}")
                }
            } finally {
                if (!stopping.get() && VpnEngineManager.state.value != VpnConnectionState.ERROR) {
                    VpnEngineManager.updateState(VpnConnectionState.DISCONNECTED)
                }
                VpnEngineManager.updateAssignedIp(null)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }, "MikrotekOpenVPN3").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopConnection() {
        stopping.set(true)
        val client = activeClient
        activeClient = null
        if (client != null) {
            Thread({
                runCatching { client.stop() }
            }, "MikrotekOpenVPNStop").start()
        }
        vpnThread = null
        VpnEngineManager.updateAssignedIp(null)
        VpnEngineManager.updateState(VpnConnectionState.DISCONNECTED)
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    override fun onRevoke() {
        VpnEngineManager.appendLog("تم إلغاء صلاحية VPN من النظام")
        stopConnection()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopConnection()
        super.onDestroy()
    }

    internal fun updateNotification(title: String, detail: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(title, detail))
    }

    private fun startForegroundCompat(title: String, detail: String) {
        ensureNotificationChannel()
        val notification = buildNotification(title, detail)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "اتصال VPN المدمج",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "حالة اتصال OpenVPN المدمج في Mikrotek Manager"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, detail: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, MikrotekVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(title)
            .setContentText(detail.ifBlank { "Mikrotek Manager OpenVPN" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "قطع الاتصال", stopIntent)
            .build()
    }

    private class Ovpn3Runner(
        private val service: MikrotekVpnService,
        private val profileContent: String,
        private val vpnUsername: String,
        private val vpnPassword: String
    ) : ClientAPI_OpenVPNClient() {

        private var tunMtu: Int = 1500
        private val addresses = mutableListOf<Pair<String, Int>>()
        private val routes = mutableListOf<Pair<String, Int>>()
        private val excludedRoutes = mutableListOf<Pair<String, Int>>()
        private val dnsServers = mutableListOf<String>()
        private var searchDomain: String? = null
        private var sessionName: String = "Mikrotek Manager VPN"
        private var tunPfd: ParcelFileDescriptor? = null

        fun runSession() {
            val config = ClientAPI_Config().apply {
                content = profileContent
                tunPersist = true
                info = true
                allowLocalLanAccess = true
                retryOnAuthFailed = false
                enableLegacyAlgorithms = false
                enableRouteEmulation = false
                compressionMode = "asym"
            }

            val eval = eval_config(config)
            if (eval.error) {
                VpnEngineManager.updateError("خطأ في ملف إعدادات OpenVPN: ${eval.message}")
                return
            }

            if (vpnUsername.isNotBlank() || vpnPassword.isNotBlank() || !eval.autologin) {
                val creds = ClientAPI_ProvideCreds().apply {
                    username = vpnUsername
                    password = vpnPassword
                    replacePasswordWithSessionID = true
                }
                val credStatus = provide_creds(creds)
                if (credStatus.error) {
                    VpnEngineManager.updateError("خطأ في بيانات الدخول: ${credStatus.message}")
                    return
                }
            }

            val status = connect()
            if (status.error && !service.stopping.get()) {
                VpnEngineManager.updateError("فشل الاتصال بالـ VPN: ${status.message.ifBlank { status.status }}")
            }
            closeTun()
        }

        override fun tun_builder_new(): Boolean {
            tunMtu = 1500
            addresses.clear()
            routes.clear()
            excludedRoutes.clear()
            dnsServers.clear()
            searchDomain = null
            return true
        }

        override fun tun_builder_set_layer(layer: Int): Boolean = layer == 3

        override fun tun_builder_set_remote_address(address: String, ipv6: Boolean): Boolean {
            return true
        }

        override fun tun_builder_set_mtu(mtu: Int): Boolean {
            if (mtu in 576..9000) tunMtu = mtu
            return true
        }

        override fun tun_builder_set_session_name(name: String): Boolean {
            if (name.isNotBlank()) sessionName = name
            return true
        }

        override fun tun_builder_add_address(
            address: String,
            prefixLength: Int,
            gateway: String?,
            ipv6: Boolean,
            net30: Boolean
        ): Boolean {
            if (!ipv6) {
                addresses += address to prefixLength
                VpnEngineManager.updateAssignedIp(address)
            }
            return true
        }

        override fun tun_builder_add_route(
            address: String,
            prefixLength: Int,
            metric: Int,
            ipv6: Boolean
        ): Boolean {
            if (address == "remote_host" || ipv6) return true
            routes += address to prefixLength
            return true
        }

        override fun tun_builder_exclude_route(
            address: String,
            prefixLength: Int,
            metric: Int,
            ipv6: Boolean
        ): Boolean {
            if (!ipv6) {
                excludedRoutes += address to prefixLength
            }
            return true
        }

        override fun tun_builder_add_dns_server(address: String, ipv6: Boolean): Boolean {
            if (!ipv6 && address.isNotBlank()) {
                dnsServers += address
            }
            return true
        }

        override fun tun_builder_add_search_domain(domain: String): Boolean {
            if (domain.isNotBlank()) searchDomain = domain
            return true
        }

        override fun tun_builder_reroute_gw(ipv4: Boolean, ipv6: Boolean, flags: Long): Boolean {
            if (ipv4) {
                routes += "0.0.0.0" to 0
            }
            return true
        }

        override fun tun_builder_establish(): Int {
            closeTun()
            val builder = service.Builder()
                .setSession(sessionName)
                .setMtu(tunMtu)

            for ((ip, prefix) in addresses) {
                runCatching { builder.addAddress(ip, prefix) }
            }

            for ((net, prefix) in routes) {
                runCatching { builder.addRoute(net, prefix) }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                for ((net, prefix) in excludedRoutes) {
                    runCatching {
                        builder.excludeRoute(IpPrefix(InetAddress.getByName(net), prefix))
                    }
                }
            }

            for (dns in dnsServers) {
                runCatching { builder.addDnsServer(dns) }
            }

            searchDomain?.let { runCatching { builder.addSearchDomain(it) } }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            builder.setUnderlyingNetworks(null)

            val pfd = builder.establish() ?: return -1
            tunPfd = pfd
            return pfd.detachFd()
        }

        override fun socket_protect(socket: Int, remote: String?, ipv6: Boolean): Boolean {
            return service.protect(socket)
        }

        override fun pause_on_connection_timeout(): Boolean = false

        override fun log(arg0: ClientAPI_LogInfo?) {
            val text = arg0?.text?.trimEnd() ?: return
            if (text.isNotBlank()) {
                VpnEngineManager.appendLog(text)
            }
        }

        override fun event(event: ClientAPI_Event?) {
            val name = event?.name ?: return
            val info = event.info.orEmpty()
            VpnEngineManager.appendLog("EVENT $name${if (info.isNotBlank()) ": $info" else ""}")

            when (name) {
                "RESOLVE", "WAIT", "CONNECTING", "GET_CONFIG", "ASSIGN_IP", "RECONNECTING" -> {
                    VpnEngineManager.updateState(VpnConnectionState.CONNECTING)
                    service.updateNotification("جاري الاتصال بالـ VPN...", service.serverLabel)
                }
                "CONNECTED" -> {
                    VpnEngineManager.updateState(VpnConnectionState.CONNECTED)
                    val ip = VpnEngineManager.assignedIp.value
                    val detail = if (!ip.isNullOrBlank()) "${service.serverLabel} ($ip)" else service.serverLabel
                    service.updateNotification("VPN متصل — Mikrotek Manager", detail)
                }
                "DISCONNECTED" -> {
                    if (!service.stopping.get() && VpnEngineManager.state.value != VpnConnectionState.ERROR) {
                        VpnEngineManager.updateState(VpnConnectionState.DISCONNECTED)
                    }
                }
                "AUTH_FAILED" -> {
                    VpnEngineManager.updateError("فشل تسجيل الدخول للـ VPN — تأكد من اسم المستخدم وكلمة المرور")
                }
                "CERT_VERIFY_FAIL" -> {
                    VpnEngineManager.updateError("فشل التحقق من شهادة الأمان (CA) للسيرفر")
                }
                "CONNECTION_TIMEOUT", "TRANSPORT_ERROR", "CLIENT_HALT", "TUN_SETUP_FAILED" -> {
                    if (!service.stopping.get()) {
                        val suffix = if (info.isNotBlank()) " ($info)" else ""
                        VpnEngineManager.updateError("تعذر الاتصال بسيرفر VPN$suffix — تأكد من فتح بورت TCP 443 على راوتر الإنترنت")
                    }
                }
            }
        }

        private fun closeTun() {
            runCatching { tunPfd?.close() }
            tunPfd = null
        }
    }
}
