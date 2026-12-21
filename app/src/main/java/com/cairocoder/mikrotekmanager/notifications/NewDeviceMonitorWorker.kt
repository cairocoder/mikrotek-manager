package com.cairocoder.mikrotekmanager.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.SettingsStore
import com.cairocoder.mikrotekmanager.data.UsageHistoryStore
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import java.util.concurrent.TimeUnit

class NewDeviceMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SettingsStore(applicationContext)
        val settings = store.load()
        if (settings.demoMode || settings.password.isBlank()) return Result.success()

        return runCatching {
            val snapshot = MikroTikRepository().fetchSnapshot(settings)
            UsageHistoryStore(applicationContext).recordSnapshot(snapshot.devices)
            if (store.loadNewDeviceNotificationsEnabled()) {
                val pending = snapshot.devices.filter { it.status == DeviceStatus.PENDING }
                if (pending.isNotEmpty()) {
                    NewDeviceNotifier.notifyNewPendingDevices(applicationContext, pending)
                }
            }
            Result.success()
        }.getOrDefault(Result.success())
    }

    companion object {
        private const val WORK_NAME = "mikrotek_new_device_monitor"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<NewDeviceMonitorWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
