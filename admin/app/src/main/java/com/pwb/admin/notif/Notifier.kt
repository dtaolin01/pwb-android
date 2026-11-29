package com.pwb.admin.notif

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pwb.admin.MainActivity
import com.pwb.admin.R
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.Notif
import com.pwb.admin.data.SessionStore
import java.util.concurrent.TimeUnit

/**
 * Cek kejadian penting dari server tiap 15 menit (batas minimum Android) walau aplikasi ditutup,
 * lalu munculkan notifikasi HP: truk masuk pabrik, berangkat, tiba, selesai, pesan masuk,
 * pendaftaran akun baru, dan GPS supir mati. Selama aplikasi terbuka dicek tiap 30 detik.
 */
class NotifWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val session = SessionStore(applicationContext)
        val token = session.token ?: return Result.success()

        return try {
            Notifier.cekDanTampilkan(applicationContext, token, session)
            Result.success()
        } catch (e: AdminApi.ApiException) {
            if (e.isUnauthorized) {
                session.hapus()
                NotifScheduler.stop(applicationContext)
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }
}

object NotifScheduler {
    private const val NAME = "pwb_admin_notif"

    fun start(context: Context) {
        val request = PeriodicWorkRequestBuilder<NotifWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }
}

object Notifier {
    const val EXTRA_PENGIRIMAN_ID = "pengiriman_id"
    const val EXTRA_BUKA = "buka"          // "pesan" | "akun" | "notifikasi"

    private const val CH_PENGIRIMAN = "admin_pengiriman"
    private const val CH_PERINGATAN = "admin_peringatan"
    private const val CH_LAIN = "admin_lain"

    /** Ambil notifikasi baru dari server, tampilkan, lalu simpan ID terakhir. Mengembalikan jumlahnya. */
    suspend fun cekDanTampilkan(context: Context, token: String, session: SessionStore): Int {
        val baru = AdminApi.notifikasi(token, setelah = session.notifikasiTerakhirId)
        baru.filter { session.notifAktif(kelompok(it.jenis)) }.forEach { tampilkan(context, it) }
        if (baru.isNotEmpty()) session.notifikasiTerakhirId = baru.maxOf { it.id }
        return baru.size
    }

    /** terlambat & gps = peringatan */
    fun kelompok(jenis: String) = if (jenis == "terlambat") "gps" else jenis

    fun buatChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CH_PENGIRIMAN, "Status pengiriman", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Truk masuk pabrik, berangkat, tiba, dan pengiriman selesai" }
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_PERINGATAN, "Peringatan", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "GPS supir mati dan pengiriman terlambat" }
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_LAIN, "Pesan & akun", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Pesan dari website dan pendaftaran akun admin baru" }
            )
        }
    }

    @SuppressLint("MissingPermission")   // izin dicek di baris pertama
    private fun tampilkan(context: Context, n: Notif) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        buatChannel(context)

        val channel = when (n.jenis) {
            "status" -> CH_PENGIRIMAN
            "gps", "terlambat" -> CH_PERINGATAN
            else -> CH_LAIN
        }

        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply {
                when {
                    n.pengirimanId != null -> putExtra(EXTRA_PENGIRIMAN_ID, n.pengirimanId)
                    n.jenis == "pesan" -> putExtra(EXTRA_BUKA, "pesan")
                    n.jenis == "akun" -> putExtra(EXTRA_BUKA, "akun")
                    else -> putExtra(EXTRA_BUKA, "notifikasi")
                }
            }
        val buka = PendingIntent.getActivity(
            context, n.id.toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notif_admin)
            .setColor(0xFF0B3275.toInt())
            .setContentTitle(n.judul)
            .setContentText(n.isi)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.isi))
            .setPriority(if (channel == CH_LAIN) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(buka)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(n.id.toInt(), notif)
    }
}
