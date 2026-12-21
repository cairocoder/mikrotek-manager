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
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class MikrotekVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.cairocoder.mikrotekmanager.vpn.START"
        const val ACTION_STOP = "com.cairocoder.mikrotekmanager.vpn.STOP"

        const val EXTRA_PROFILE = "extra_profile"
        const val EXTRA_USERNAME = "extra_username"
        const val EXTRA_PASSWORD = "extra_password"
        const val EXTRA_SERVER_LABEL = "extra_server_label"
        const val EXTRA_GENERATION = "extra_generation"

        private const val CHANNEL_ID = "mikrotek_vpn_channel"
        private const val NOTIFICATION_ID = 44301
        private const val CONNECT_WATCHDOG_SECONDS = 18L

        @Volatile
        private var nativeLoaded = false

        private fun ensureNativeLoaded(gen: Long): Boolean {
            if (nativeLoaded) return true
            return runCatching {
                System.loadLibrary("ovpn3")
                nativeLoaded = true
                true
            }.getOrElse { err ->
                VpnEngineManager.updateError("Native OpenVPN library error: ${err.message}", "TUN_SETUP_FAILED", gen)
                false
            }
        }
    }

    private val activeGeneration = AtomicLong(0L)
    private val watchdogExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "MikrotekVpnWatchdog").apply { isDaemon = true }
    }

    @Volatile
    private var watchdogFuture: ScheduledFuture<*>? = null

    @Volatile
    private var vpnThread: Thread? = null

    @Volatile
    private var activeClient: Ovpn3Runner? = null

    private var serverLabel: String = ""

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                activeGeneration.incrementAndGet()
                teardownActiveRunner(updateEngineDisconnected = true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val profile = intent.getStringExtra(EXTRA_PROFILE).orEmpty()
                val username = intent.getStringExtra(EXTRA_USERNAME).orEmpty()
                val password = intent.getStringExtra(EXTRA_PASSWORD).orEmpty()
                serverLabel = intent.getStringExtra(EXTRA_SERVER_LABEL).orEmpty()
                val gen = intent.getLongExtra(EXTRA_GENERATION, VpnEngineManager.currentGeneration())

                if (profile.isBlank()) {
                    VpnEngineManager.updateError("Empty OpenVPN profile", "CONFIG_ERROR", gen)
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundCompat("VPN Connecting...", serverLabel)
                startConnection(profile, username, password, gen)
                return START_NOT_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startConnection(profile: String, username: String, password: String, gen: Long) {
        // 1. Force-teardown any previous/stuck attempt cleanly WITHOUT touching the new generation's state
        activeGeneration.set(gen)
        teardownActiveRunner(updateEngineDisconnected = false)

        if (!ensureNativeLoaded(gen)) {
            stopSelfIfCurrent(gen)
            return
        }

        VpnEngineManager.updateState(VpnConnectionState.CONNECTING, gen)

        val runner = Ovpn3Runner(
            service = this,
            generation = gen,
            profileContent = profile,
            vpnUsername = username,
            vpnPassword = password
        )
        activeClient = runner

        // 2. Schedule 18-second connect watchdog so a blocked/offline network NEVER hangs the engine
        cancelWatchdog()
        watchdogFuture = watchdogExecutor.schedule({
            if (isCurrent(gen) && VpnEngineManager.state.value == VpnConnectionState.CONNECTING) {
                VpnEngineManager.appendLog("Connect watchdog timeout (${CONNECT_WATCHDOG_SECONDS}s) — aborting hung attempt", gen)
                runner.markAborted()
                runCatching { runner.stop() }
                runner.closeTun()
                VpnEngineManager.updateError(
                    "Connection timed out after ${CONNECT_WATCHDOG_SECONDS}s (server or TCP 443 unreachable)",
                    "CONNECTION_TIMEOUT",
                    gen
                )
            }
        }, CONNECT_WATCHDOG_SECONDS, TimeUnit.SECONDS)

        vpnThread = Thread({
            try {
                runner.runSession()
            } catch (t: Throwable) {
                if (isCurrent(gen) && !runner.isAborted()) {
                    VpnEngineManager.updateError(t.message ?: t.javaClass.simpleName, "TRANSPORT_ERROR", gen)
                }
            } finally {
                runner.closeTun()
                if (isCurrent(gen)) {
                    cancelWatchdog()
                    if (!runner.isAborted() && VpnEngineManager.state.value != VpnConnectionState.ERROR) {
                        VpnEngineManager.updateState(VpnConnectionState.DISCONNECTED, gen)
                    }
                    VpnEngineManager.updateAssignedIp(null, gen)
                    runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
                    stopSelf()
                }
            }
        }, "MikrotekOpenVPN3-g$gen").apply {
            isDaemon = true
            start()
        }
    }

    private fun teardownActiveRunner(updateEngineDisconnected: Boolean) {
        cancelWatchdog()
        val oldClient = activeClient
        val oldThread = vpnThread
        activeClient = null
        vpnThread = null

        if (oldClient != null) {
            oldClient.markAborted()
            oldClient.closeTun()
            val stopper = Thread({
                runCatching { oldClient.stop() }
            }, "MikrotekOpenVPNStop").apply {
                isDaemon = true
                start()
            }
            // Brief join so native client exits cleanly before a new socket binds
            runCatching { stopper.join(400L) }
        }
        runCatching { oldThread?.interrupt() }

        if (updateEngineDisconnected) {
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        }
    }

    private fun cancelWatchdog() {
        runCatching { watchdogFuture?.cancel(false) }
        watchdogFuture = null
    }

    private fun isCurrent(gen: Long): Boolean =
        activeGeneration.get() == gen && VpnEngineManager.isCurrentGeneration(gen)

    private fun stopSelfIfCurrent(gen: Long) {
        if (isCurrent(gen)) {
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            stopSelf()
        }
    }

    override fun onRevoke() {
        val gen = activeGeneration.get()
        VpnEngineManager.appendLog("VPN permission revoked by system", gen)
        VpnEngineManager.recordPermissionDenied()
        activeGeneration.incrementAndGet()
        teardownActiveRunner(updateEngineDisconnected = true)
        super.onRevoke()
    }

    override fun onDestroy() {
        activeGeneration.incrementAndGet()
        teardownActiveRunner(updateEngineDisconnected = true)
        runCatching { watchdogExecutor.shutdownNow() }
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
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            run {
                // Re-creating an existing channel updates its user-visible name (rebrand to MikroGuard).
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "MikroGuard Built-in VPN",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Embedded OpenVPN 3 tunnel for remote MikroTik management"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(title: String, detail: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, MikrotekVpnService::class.java).apply { action = ACTION_STOP }
        val pendingStop = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(title)
            .setContentText(detail.ifBlank { "MikroGuard" })
            .setOngoing(true)
            .setContentIntent(pendingOpen)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Disconnect", pendingStop)
            .build()
    }

    private class Ovpn3Runner(
        private val service: MikrotekVpnService,
        private val generation: Long,
        private val profileContent: String,
        private val vpnUsername: String,
        private val vpnPassword: String
    ) : ClientAPI_OpenVPNClient() {

        private val aborted = AtomicBoolean(false)
        private var tunMtu: Int = 1500
        private val addresses = mutableListOf<Pair<String, Int>>()
        private val routes = mutableListOf<Pair<String, Int>>()
        private val excludedRoutes = mutableListOf<Pair<String, Int>>()
        private val dnsServers = mutableListOf<String>()
        private var searchDomain: String? = null
        private var sessionName: String = "MikroGuard VPN"

        @Volatile
        private var tunPfd: ParcelFileDescriptor? = null

        fun markAborted() {
            aborted.set(true)
        }

        fun isAborted(): Boolean = aborted.get()

        fun runSession() {
            if (!service.isCurrent(generation) || aborted.get()) return
            VpnEngineManager.updateStep(0, generation)
            val config = ClientAPI_Config().apply {
                content = profileContent
                tunPersist = false
                info = true
                allowLocalLanAccess = true
                retryOnAuthFailed = false
                enableLegacyAlgorithms = false
                enableRouteEmulation = false
                compressionMode = "asym"
            }

            val eval = eval_config(config)
            if (eval.error) {
                VpnEngineManager.updateError("Config parse error: ${eval.message}", "CONFIG_ERROR", generation)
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
                    VpnEngineManager.updateError("Credentials error: ${credStatus.message}", "AUTH_FAILED", generation)
                    return
                }
            }

            if (!service.isCurrent(generation) || aborted.get()) return
            VpnEngineManager.updateStep(1, generation)
            val status = connect()
            if (status.error && service.isCurrent(generation) && !aborted.get()) {
                val raw = status.message.ifBlank { status.status }
                VpnEngineManager.updateError(raw, status.status, generation)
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
        override fun tun_builder_set_remote_address(address: String, ipv6: Boolean): Boolean = true
        override fun tun_builder_set_mtu(mtu: Int): Boolean {
            if (mtu in 1280..9000) tunMtu = mtu
            return true
        }
        override fun tun_builder_set_session_name(name: String): Boolean {
            if (name.isNotBlank()) sessionName = name
            return true
        }
        override fun tun_builder_add_address(address: String, prefix_length: Int, gateway: String?, ipv6: Boolean, net30: Boolean): Boolean {
            if (!ipv6 && address.isNotBlank()) {
                addresses += address to prefix_length
                VpnEngineManager.updateAssignedIp(address, generation)
            }
            return true
        }
        override fun tun_builder_add_route(address: String, prefix_length: Int, metric: Int, ipv6: Boolean): Boolean {
            if (!ipv6 && address.isNotBlank()) routes += address to prefix_length
            return true
        }
        override fun tun_builder_exclude_route(address: String, prefix_length: Int, metric: Int, ipv6: Boolean): Boolean {
            if (!ipv6 && address.isNotBlank()) excludedRoutes += address to prefix_length
            return true
        }
        override fun tun_builder_add_dns_server(address: String, ipv6: Boolean): Boolean {
            if (!ipv6 && address.isNotBlank()) dnsServers += address
            return true
        }
        override fun tun_builder_add_search_domain(domain: String): Boolean {
            if (domain.isNotBlank()) searchDomain = domain
            return true
        }
        override fun tun_builder_reroute_gw(ipv4: Boolean, ipv6: Boolean, flags: Long): Boolean {
            if (ipv4) routes += "0.0.0.0" to 0
            return true
        }

        override fun tun_builder_establish(): Int {
            if (!service.isCurrent(generation) || aborted.get()) return -1
            closeTun()
            val builder = service.Builder()
                .setSession(sessionName)
                .setMtu(tunMtu)

            for ((ip, prefix) in addresses) runCatching { builder.addAddress(ip, prefix) }
            for ((net, prefix) in routes) runCatching { builder.addRoute(net, prefix) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                for ((net, prefix) in excludedRoutes) {
                    runCatching { builder.excludeRoute(IpPrefix(InetAddress.getByName(net), prefix)) }
                }
            }
            for (dns in dnsServers) runCatching { builder.addDnsServer(dns) }
            searchDomain?.let { runCatching { builder.addSearchDomain(it) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) builder.setMetered(false)
            builder.setUnderlyingNetworks(null)

            val pfd = builder.establish() ?: return -1
            tunPfd = pfd
            return pfd.detachFd()
        }

        override fun socket_protect(socket: Int, remote: String?, ipv6: Boolean): Boolean = service.protect(socket)
        override fun pause_on_connection_timeout(): Boolean = false

        override fun log(arg0: ClientAPI_LogInfo?) {
            if (!service.isCurrent(generation) || aborted.get()) return
            val text = arg0?.text?.trimEnd() ?: return
            if (text.isNotBlank()) VpnEngineManager.appendLog(text, generation)
        }

        override fun event(event: ClientAPI_Event?) {
            if (!service.isCurrent(generation) || aborted.get()) return
            val name = event?.name ?: return
            val info = event.info.orEmpty()
            VpnEngineManager.appendLog("EVENT $name${if (info.isNotBlank()) ": $info" else ""}", generation)

            when (name) {
                "RESOLVE", "WAIT", "CONNECTING", "RECONNECTING" -> {
                    VpnEngineManager.updateState(VpnConnectionState.CONNECTING, generation)
                    VpnEngineManager.updateStep(1, generation)
                    service.updateNotification("VPN Connecting...", service.serverLabel)
                }
                "GET_CONFIG", "AUTH" -> {
                    VpnEngineManager.updateState(VpnConnectionState.CONNECTING, generation)
                    VpnEngineManager.updateStep(2, generation)
                }
                "ASSIGN_IP", "ADD_ROUTES" -> {
                    VpnEngineManager.updateState(VpnConnectionState.CONNECTING, generation)
                    VpnEngineManager.updateStep(3, generation)
                }
                "CONNECTED" -> {
                    service.cancelWatchdog()
                    VpnEngineManager.updateState(VpnConnectionState.CONNECTED, generation)
                    val ip = VpnEngineManager.assignedIp.value
                    val detail = if (!ip.isNullOrBlank()) "${service.serverLabel} ($ip)" else service.serverLabel
                    service.updateNotification("VPN ON — MikroGuard", detail)
                }
                "DISCONNECTED" -> {
                    if (service.isCurrent(generation) && !aborted.get() && VpnEngineManager.state.value != VpnConnectionState.ERROR) {
                        VpnEngineManager.updateState(VpnConnectionState.DISCONNECTED, generation)
                    }
                }
                "AUTH_FAILED", "CERT_VERIFY_FAIL", "CONNECTION_TIMEOUT", "TRANSPORT_ERROR", "CLIENT_HALT", "TUN_SETUP_FAILED", "RESOLVE_ERROR" -> {
                    if (service.isCurrent(generation) && !aborted.get()) {
                        service.cancelWatchdog()
                        VpnEngineManager.updateError(info.ifBlank { name }, name, generation)
                    }
                }
            }
        }

        fun closeTun() {
            runCatching { tunPfd?.close() }
            tunPfd = null
        }
    }
}
