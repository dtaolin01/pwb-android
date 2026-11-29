package com.pwb.app.location

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import java.util.concurrent.TimeUnit

/**
 * "Detak" tiap ±15 menit lewat AlarmManager yang TETAP berbunyi walau HP sedang tidur (Doze).
 *
 * Kenapa perlu: saat HP lama diam (mis. di meja / truk parkir), Android masuk mode tidur dalam
 * dan berhenti memberi update GPS, sehingga lokasi tidak terkirim. Alarm ini membangunkan
 * pelacakan untuk mengambil 1 titik lokasi dan mengirimnya, lalu menjadwalkan detak berikutnya.
 */
class DetakReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!LocationSender.sudahLogin(context) || !LocationWorker.hasLocationPermission(context)) return

        jadwalkan(context)   // detak berikutnya

        if (LocationService.running) {
            LocationService.detak(context)
        } else {
            // Layanan sempat dimatikan HP → nyalakan lagi; penjaga mengirim lokasi kalau gagal
            LocationService.start(context, dariLatar = true)
            LocationScheduler.sendNow(context)
        }
    }

    companion object {
        private const val REQ = 3001
        private val JEDA_MS = TimeUnit.MINUTES.toMillis(15)

        private fun pendingIntent(context: Context, buat: Boolean): PendingIntent? {
            val flag = PendingIntent.FLAG_IMMUTABLE or
                (if (buat) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)
            return PendingIntent.getBroadcast(context, REQ, Intent(context, DetakReceiver::class.java), flag)
        }

        /** Jadwalkan detak berikutnya (menggantikan jadwal sebelumnya). */
        fun jadwalkan(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = pendingIntent(context, buat = true) ?: return
            val waktu = SystemClock.elapsedRealtime() + JEDA_MS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Boleh berbunyi saat Doze, tidak perlu izin alarm tepat waktu
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, waktu, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, waktu, pi)
            }
        }

        fun batalkan(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            pendingIntent(context, buat = false)?.let { am.cancel(it); it.cancel() }
        }
    }
}
