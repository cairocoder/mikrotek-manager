package com.cairocoder.mikrotekmanager.data

import android.content.Context
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.RefreshInterval
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings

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
            .putInt("prefs_schema_version", 2)
            .apply()
    }
}
