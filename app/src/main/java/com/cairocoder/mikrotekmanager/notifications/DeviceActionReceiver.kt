package com.cairocoder.mikrotekmanager.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.SettingsStore
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DeviceActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != NewDeviceNotifier.ACTION_ALLOW && action != NewDeviceNotifier.ACTION_BLOCK) return

        val ip = intent.getStringExtra(NewDeviceNotifier.EXTRA_IP).orEmpty()
        val mac = intent.getStringExtra(NewDeviceNotifier.EXTRA_MAC).orEmpty()
        val name = intent.getStringExtra(NewDeviceNotifier.EXTRA_NAME).orEmpty()
        val leaseId = intent.getStringExtra(NewDeviceNotifier.EXTRA_LEASE_ID).orEmpty().ifBlank { null }
        val notifId = intent.getIntExtra(NewDeviceNotifier.EXTRA_NOTIF_ID, -1)

        if (ip.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsStore(context).load()
                val repo = MikroTikRepository()
                val device = NetworkDevice(
                    ip = ip,
                    macAddress = mac,
                    hostName = name,
                    nickname = name,
                    status = DeviceStatus.PENDING,
                    isOnline = true,
                    lastSeen = "",
                    isStaticLease = false,
                    leaseId = leaseId,
                    approvedListId = null,
                    rejectedListId = null,
                    queueId = null,
                    downloadBytes = 0L,
                    uploadBytes = 0L,
                    downloadRateBps = 0L,
                    uploadRateBps = 0L,
                    maxLimit = "0/0"
                )
                if (action == NewDeviceNotifier.ACTION_ALLOW) {
                    repo.approveDevice(settings, device)
                } else {
                    repo.rejectDevice(settings, device)
                }
                if (notifId >= 0) {
                    context.getSystemService(NotificationManager::class.java)?.cancel(notifId)
                }
            } catch (_: Throwable) {
                // Keep notification if router was unreachable so user can retry inside app
            } finally {
                pendingResult.finish()
            }
        }
    }
}
