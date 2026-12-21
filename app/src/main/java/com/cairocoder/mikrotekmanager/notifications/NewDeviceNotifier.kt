package com.cairocoder.mikrotekmanager.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cairocoder.mikrotekmanager.MainActivity
import com.cairocoder.mikrotekmanager.data.SettingsStore
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.util.AppLanguage

object NewDeviceNotifier {

    const val CHANNEL_ID = "mikrotek_new_devices"
    const val ACTION_ALLOW = "com.cairocoder.mikrotekmanager.ACTION_ALLOW_DEVICE"
    const val ACTION_BLOCK = "com.cairocoder.mikrotekmanager.ACTION_BLOCK_DEVICE"

    const val EXTRA_IP = "extra_ip"
    const val EXTRA_MAC = "extra_mac"
    const val EXTRA_NAME = "extra_name"
    const val EXTRA_LEASE_ID = "extra_lease_id"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "New Wi-Fi Devices / أجهزة جديدة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new device connects to your MikroTik Wi-Fi"
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun notifyNewPendingDevices(context: Context, pendingDevices: List<NetworkDevice>) {
        val store = SettingsStore(context)
        if (!store.loadNewDeviceNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)
        val seen = store.loadSeenPendingMacs().toMutableSet()
        val lang = store.loadLanguage()
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        var changed = false
        for (device in pendingDevices) {
            val key = device.macAddress.ifBlank { device.ip }.uppercase()
            if (key in seen) continue
            seen += key
            changed = true

            val notifId = 50000 + (key.hashCode() and 0x7FFF)
            val openIntent = PendingIntent.getActivity(
                context,
                notifId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val allowIntent = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                Intent(context, DeviceActionReceiver::class.java).apply {
                    action = ACTION_ALLOW
                    putExtra(EXTRA_IP, device.ip)
                    putExtra(EXTRA_MAC, device.macAddress)
                    putExtra(EXTRA_NAME, device.displayName)
                    putExtra(EXTRA_LEASE_ID, device.leaseId.orEmpty())
                    putExtra(EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val blockIntent = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                Intent(context, DeviceActionReceiver::class.java).apply {
                    action = ACTION_BLOCK
                    putExtra(EXTRA_IP, device.ip)
                    putExtra(EXTRA_MAC, device.macAddress)
                    putExtra(EXTRA_NAME, device.displayName)
                    putExtra(EXTRA_LEASE_ID, device.leaseId.orEmpty())
                    putExtra(EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (lang == AppLanguage.EN) {
                "New Device: ${device.displayName}"
            } else {
                "جهاز جديد على الواي فاي: ${device.displayName}"
            }
            val body = "${device.ip}${if (device.macAddress.isNotBlank()) " • ${device.macAddress}" else ""}"
            val allowLabel = if (lang == AppLanguage.EN) "Allow" else "سماح"
            val blockLabel = if (lang == AppLanguage.EN) "Block" else "رفض"

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setSubText("MikroGuard")
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .addAction(0, allowLabel, allowIntent)
                .addAction(0, blockLabel, blockIntent)
                .build()

            nm.notify(notifId, notification)
        }

        if (changed) {
            store.saveSeenPendingMacs(seen)
        }
    }
}
