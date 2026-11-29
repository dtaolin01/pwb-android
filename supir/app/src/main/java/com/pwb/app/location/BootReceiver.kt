package com.pwb.app.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Menyalakan pelacakan otomatis tanpa membuka aplikasi:
 *  - setelah HP dinyalakan / restart,
 *  - setelah aplikasi diperbarui (update dari website).
 * Android mengizinkan layanan lokasi dimulai dari sini walau aplikasi tidak dibuka.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",          // beberapa HP (Vivo, Oppo, Xiaomi, HTC)
            "com.htc.intent.action.QUICKBOOT_POWERON" -> {
                if (LocationSender.sudahLogin(context) && LocationWorker.hasLocationPermission(context)) {
                    LocationScheduler.start(context, dariLatar = true)   // penjaga 15 menit + layanan pelacakan
                }
            }
        }
    }
}
