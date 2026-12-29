package com.cairocoder.mikrotekmanager.data

import android.content.Context
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.RefreshInterval
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnSetupMode
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("mikrotek_manager_prefs", Context.MODE_PRIVATE)

    fun load(): RouterSettings {
        migrateIfNeeded()
        val protocolName = prefs.getString("protocol", RouterProtocol.REST_V7.name)
        val modeName = prefs.getString("connection_mode", ConnectionMode.AUTO.name)
        val refreshName = prefs.getString("refresh_interval", RefreshInterval.SEC_10.name)
        return RouterSettings(
            localHost = prefs.getString("local_host", "192.168.88.1") ?: "192.168.88.1",
            wireguardHost = prefs.getString("wg_host", "10.10.20.1") ?: "10.10.20.1",
            port = prefs.getInt("port", 80),
            username = prefs.getString("username", "mikrotek_app") ?: "mikrotek_app",
            password = prefs.getString("password", "") ?: "",
            protocol = runCatching { RouterProtocol.valueOf(protocolName!!) }.getOrDefault(RouterProtocol.REST_V7),
            useTls = prefs.getBoolean("use_tls", false),
            connectionMode = runCatching { ConnectionMode.valueOf(modeName!!) }.getOrDefault(ConnectionMode.AUTO),
            refreshInterval = runCatching { RefreshInterval.valueOf(refreshName!!) }.getOrDefault(RefreshInterval.SEC_10),
            demoMode = prefs.getBoolean("demo_mode", false)
        )
    }

    private fun migrateIfNeeded() {
        val version = prefs.getInt("prefs_schema_version", 1)
        if (version < 2) {
            val editor = prefs.edit()
            val savedWg = prefs.getString("wg_host", null)
            if (savedWg == null || savedWg == "10.10.10.1") {
                editor.putString("wg_host", "10.10.20.1")
            }
            val savedPwd = prefs.getString("password", "")
            if (savedPwd.isNullOrBlank()) {
                editor.putBoolean("demo_mode", false)
            }
            editor.putInt("prefs_schema_version", 2)
            editor.apply()
        }
    }

    fun save(settings: RouterSettings) {
        prefs.edit()
            .putString("local_host", settings.localHost.trim())
            .putString("wg_host", settings.wireguardHost.trim())
            .putInt("port", settings.port)
            .putString("username", settings.username.trim())
            .putString("password", settings.password)
            .putString("protocol", settings.protocol.name)
            .putBoolean("use_tls", settings.useTls)
            .putString("connection_mode", settings.connectionMode.name)
            .putString("refresh_interval", settings.refreshInterval.name)
            .putBoolean("demo_mode", settings.demoMode)
            .putInt("prefs_schema_version", 4)
            .apply()
    }

    fun loadLanguage(): AppLanguage {
        val name = prefs.getString("app_language", AppLanguage.AR.name)
        return runCatching { AppLanguage.valueOf(name!!) }.getOrDefault(AppLanguage.AR)
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString("app_language", language.name).apply()
    }

    fun hasCompletedSetupWizard(): Boolean {
        if (prefs.contains("setup_wizard_completed")) {
            return prefs.getBoolean("setup_wizard_completed", false)
        }
        return !prefs.getString("password", "").isNullOrBlank()
    }

    fun setSetupWizardCompleted(completed: Boolean) {
        prefs.edit().putBoolean("setup_wizard_completed", completed).apply()
    }

    fun loadNewDeviceNotificationsEnabled(): Boolean =
        prefs.getBoolean("new_device_notifications_enabled", true)

    fun saveNewDeviceNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("new_device_notifications_enabled", enabled).apply()
    }

    fun loadSeenPendingMacs(): Set<String> =
        prefs.getStringSet("seen_pending_macs", emptySet()) ?: emptySet()

    fun saveSeenPendingMacs(macs: Set<String>) {
        prefs.edit().putStringSet("seen_pending_macs", macs).apply()
    }

    fun loadDeviceTypes(): Map<String, DeviceType> {
        val raw = prefs.getString("device_types_json", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, DeviceType>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = runCatching { DeviceType.valueOf(obj.getString(k)) }.getOrNull()
                if (v != null) map[k.uppercase()] = v
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun saveDeviceType(mac: String, type: DeviceType) {
        if (mac.isBlank()) return
        val current = loadDeviceTypes().toMutableMap()
        current[mac.uppercase()] = type
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v.name) }
        prefs.edit().putString("device_types_json", obj.toString()).apply()
    }

    fun loadVpnConfig(): VpnConfig {
        val modeName = prefs.getString("vpn_setup_mode", VpnSetupMode.AUTO_SETUP.name)
        return VpnConfig(
            setupMode = runCatching { VpnSetupMode.valueOf(modeName!!) }.getOrDefault(VpnSetupMode.AUTO_SETUP),
            profileContent = prefs.getString("vpn_profile_content", "") ?: "",
            profileName = prefs.getString("vpn_profile_name", "") ?: "",
            serverHost = prefs.getString("vpn_server_host", "") ?: "",
            serverPort = prefs.getInt("vpn_server_port", 443),
            protocol = prefs.getString("vpn_protocol", "tcp") ?: "tcp",
            username = prefs.getString("vpn_username", "") ?: "",
            password = prefs.getString("vpn_password", "") ?: "",
            caCertPem = prefs.getString("vpn_ca_pem", "") ?: "",
            autoConnectOnRemote = prefs.getBoolean("vpn_auto_connect", true),
            wanIpHint = prefs.getString("vpn_wan_ip_hint", "") ?: "",
            configuredAtMillis = prefs.getLong("vpn_configured_at", 0L)
        )
    }

    fun saveVpnConfig(config: VpnConfig) {
        prefs.edit()
            .putString("vpn_setup_mode", config.setupMode.name)
            .putString("vpn_profile_content", config.profileContent)
            .putString("vpn_profile_name", config.profileName)
            .putString("vpn_server_host", config.serverHost.trim())
            .putInt("vpn_server_port", config.serverPort)
            .putString("vpn_protocol", config.protocol.trim().lowercase())
            .putString("vpn_username", config.username.trim())
            .putString("vpn_password", config.password)
            .putString("vpn_ca_pem", config.caCertPem.trim())
            .putBoolean("vpn_auto_connect", config.autoConnectOnRemote)
            .putString("vpn_wan_ip_hint", config.wanIpHint.trim())
            .putLong("vpn_configured_at", config.configuredAtMillis)
            .apply()
    }

    fun loadPendingFirstSeenMap(): Map<String, Long> {
        val raw = prefs.getString("pending_first_seen_json", "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, 0L)
                if (v > 0L) map[k.uppercase()] = v
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun syncPendingFirstSeen(activePendingMacs: Collection<String>, nowMillis: Long = System.currentTimeMillis()): Map<String, Long> {
        val existing = loadPendingFirstSeenMap()
        val activeSet = activePendingMacs.map { it.trim().uppercase() }.filter { it.isNotBlank() }.toSet()
        val updated = LinkedHashMap<String, Long>()
        for (mac in activeSet) {
            updated[mac] = existing[mac] ?: nowMillis
        }
        val obj = org.json.JSONObject()
        updated.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("pending_first_seen_json", obj.toString()).apply()
        return updated
    }

    fun loadVpnManuallyDisconnected(): Boolean =
        prefs.getBoolean("vpn_manually_disconnected", false)

    fun saveVpnManuallyDisconnected(disconnected: Boolean) {
        prefs.edit().putBoolean("vpn_manually_disconnected", disconnected).apply()
    }

    fun clearVpnConfig() {
        prefs.edit()
            .remove("vpn_profile_content")
            .remove("vpn_profile_name")
            .remove("vpn_server_host")
            .remove("vpn_server_port")
            .remove("vpn_protocol")
            .remove("vpn_username")
            .remove("vpn_password")
            .remove("vpn_ca_pem")
            .remove("vpn_wan_ip_hint")
            .remove("vpn_configured_at")
            .putBoolean("vpn_manually_disconnected", false)
            .apply()
    }

    fun loadCloudApiUrl(): String =
        CloudConfigDefaults.resolveUrl(
            savedUrl = prefs.getString("cloud_api_url", null),
            buildDefaultUrl = com.cairocoder.mikrotekmanager.BuildConfig.DEFAULT_CLOUD_URL,
            fallbackUrl = com.cairocoder.mikrotekmanager.model.TrafficFlowStatus.DEFAULT_CLOUD_API_URL
        )

    fun saveCloudApiUrl(url: String) {
        val clean = url.trim().trimEnd('/').ifBlank {
            com.cairocoder.mikrotekmanager.model.TrafficFlowStatus.DEFAULT_CLOUD_API_URL
        }
        prefs.edit().putString("cloud_api_url", clean).apply()
    }

    /** Per-router token issued automatically by /api/v1/analytics/register (never typed by the user). */
    fun loadCloudApiToken(): String =
        prefs.getString("cloud_api_token", "").orEmpty().trim()

    fun loadCloudRouterId(): String =
        prefs.getString("cloud_router_id", "").orEmpty().trim()

    fun saveCloudRouterId(routerId: String) {
        prefs.edit().putString("cloud_router_id", routerId.trim()).apply()
    }

    fun loadCloudRouterWanIp(): String =
        prefs.getString("cloud_router_wan_ip", "").orEmpty().trim()

    fun saveCloudRouterWanIp(ip: String) {
        prefs.edit().putString("cloud_router_wan_ip", ip.trim()).apply()
    }

    fun saveCloudApiToken(token: String) {
        prefs.edit().putString("cloud_api_token", token.trim()).apply()
    }
}
