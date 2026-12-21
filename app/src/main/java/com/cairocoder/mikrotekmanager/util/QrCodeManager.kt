package com.cairocoder.mikrotekmanager.util

import android.graphics.Bitmap
import android.graphics.Color
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnSetupMode
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import java.util.Base64

data class SharedConfigPayload(
    val localHost: String,
    val wireguardHost: String,
    val port: Int,
    val username: String,
    val password: String?,
    val protocol: RouterProtocol,
    val useTls: Boolean,
    val connectionMode: ConnectionMode,
    val vpnHost: String,
    val vpnPort: Int,
    val vpnProtocol: String,
    val vpnUsername: String,
    val vpnPassword: String?,
    val vpnCaPem: String,
    val includedPasswords: Boolean
)

object QrCodeManager {

    const val SCHEME_PREFIX = "mikrotek://config?v=1&data="

    fun encodeConfig(
        settings: RouterSettings,
        vpnConfig: VpnConfig,
        includePasswords: Boolean
    ): String {
        val json = JSONObject().apply {
            put("v", 1)
            put("lh", settings.localHost.trim())
            put("wh", settings.wireguardHost.trim())
            put("p", settings.port)
            put("u", settings.username.trim())
            put("pr", settings.protocol.name)
            put("tls", settings.useTls)
            put("cm", settings.connectionMode.name)
            put("vh", vpnConfig.serverHost.trim())
            put("vp", vpnConfig.serverPort)
            put("vpr", vpnConfig.protocol.trim().ifBlank { "tcp" })
            put("vu", vpnConfig.username.trim())
            put("vca", vpnConfig.caCertPem.trim())
            put("pwInc", includePasswords)
            if (includePasswords) {
                put("pw", settings.password)
                put("vpw", vpnConfig.password)
            }
        }
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(json.toString().toByteArray(Charsets.UTF_8))
        return SCHEME_PREFIX + b64
    }

    fun decodeConfig(raw: String): SharedConfigPayload {
        val trimmed = raw.trim()
        val encoded = when {
            trimmed.startsWith(SCHEME_PREFIX) -> trimmed.removePrefix(SCHEME_PREFIX)
            trimmed.startsWith("{") -> null
            else -> throw IllegalArgumentException("Invalid MikroGuard QR config format")
        }
        val jsonText = if (encoded != null) {
            String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8)
        } else {
            trimmed
        }
        val json = JSONObject(jsonText)
        val pwIncluded = json.optBoolean("pwInc", false)
        return SharedConfigPayload(
            localHost = json.optString("lh", "192.168.88.1").ifBlank { "192.168.88.1" },
            wireguardHost = json.optString("wh", "10.10.20.1").ifBlank { "10.10.20.1" },
            port = json.optInt("p", 80),
            username = json.optString("u", "mikrotek_app"),
            password = if (pwIncluded && json.has("pw")) json.optString("pw", "") else null,
            protocol = runCatching { RouterProtocol.valueOf(json.optString("pr", "REST_V7")) }.getOrDefault(RouterProtocol.REST_V7),
            useTls = json.optBoolean("tls", false),
            connectionMode = runCatching { ConnectionMode.valueOf(json.optString("cm", "AUTO")) }.getOrDefault(ConnectionMode.AUTO),
            vpnHost = json.optString("vh", ""),
            vpnPort = json.optInt("vp", 443),
            vpnProtocol = json.optString("vpr", "tcp").ifBlank { "tcp" },
            vpnUsername = json.optString("vu", ""),
            vpnPassword = if (pwIncluded && json.has("vpw")) json.optString("vpw", "") else null,
            vpnCaPem = json.optString("vca", ""),
            includedPasswords = pwIncluded
        )
    }

    fun applyPayloadToSettings(current: RouterSettings, payload: SharedConfigPayload): RouterSettings =
        current.copy(
            localHost = payload.localHost,
            wireguardHost = payload.wireguardHost,
            port = payload.port,
            username = payload.username,
            password = payload.password ?: current.password,
            protocol = payload.protocol,
            useTls = payload.useTls,
            connectionMode = payload.connectionMode
        )

    fun applyPayloadToVpn(current: VpnConfig, payload: SharedConfigPayload): VpnConfig {
        if (payload.vpnHost.isBlank()) return current
        return current.copy(
            setupMode = VpnSetupMode.MANUAL,
            profileContent = "",
            profileName = "QR: ${payload.vpnHost}:${payload.vpnPort}",
            serverHost = payload.vpnHost,
            serverPort = payload.vpnPort,
            protocol = payload.vpnProtocol,
            username = payload.vpnUsername.ifBlank { current.username },
            password = payload.vpnPassword ?: current.password,
            caCertPem = payload.vpnCaPem.ifBlank { current.caCertPem },
            configuredAtMillis = System.currentTimeMillis()
        )
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        return runCatching { MultiFormatReader().decode(binaryBitmap).text }.getOrNull()
    }
}
