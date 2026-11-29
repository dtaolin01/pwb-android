package com.pwb.checker.notif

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
import com.pwb.checker.MainActivity
import com.pwb.checker.R
import com.pwb.checker.data.CheckerApi
import com.pwb.checker.data.SessionStore
import java.util.concurrent.TimeUnit

/**
 * Cek notifikasi baru dari server tiap 15 menit (batas minimum Android),
 * lalu munculkan notifikasi di HP: "Budi Santoso – KT 1234 AB sudah mendekati pabrik".
 * Selama aplikasi terbuka, pengecekan juga dilakukan tiap 30 detik oleh MainActivity.
 */
class NotifWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val session = SessionStore(applicationContext)
        val token = session.token ?: return Result.success()

        return try {
            Notifier.cekDanTampilkan(applicationContext, token, session)
            Result.success()
        } catch (e: CheckerApi.ApiException) {
            if (e.isUnauthorized) {
                session.clear()
                NotifScheduler.stop(applicationContext)
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }
}

object NotifScheduler {
    private const val NAME = "pwb_checker_notif"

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
    private const val CHANNEL_ID = "truk_pabrik"

    /** Ambil notifikasi baru dari server, tampilkan, lalu simpan ID terakhir. Mengembalikan jumlahnya. */
    suspend fun cekDanTampilkan(context: Context, token: String, session: SessionStore): Int {
        val hasil = CheckerApi.notifikasi(token, setelah = session.notifikasiTerakhirId)
        hasil.data.forEach { tampilkan(context, it) }
        if (hasil.data.isNotEmpty()) {
            session.notifikasiTerakhirId = hasil.data.maxOf { it.id }
        }
        return hasil.data.size
    }

    fun buatChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Truk di pabrik",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Truk mendekati, tiba di, atau keluar dari pabrik" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")   // izin dicek di baris pertama
    private fun tampilkan(context: Context, n: CheckerApi.Notifikasi) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        buatChannel(context)

        val buka = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_truk)
            .setContentTitle(n.judul)
            .setContentText(n.pesan)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.pesan))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(buka)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(n.id.toInt(), notif)
    }
}
