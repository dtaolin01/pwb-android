package com.pwb.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * PENJAGA pelacakan, dijalankan WorkManager tiap 15 menit (tetap jalan walau aplikasi ditutup
 * dan setelah HP restart):
 *  1. Kalau [LocationService] mati (dibunuh HP / belum menyala) → nyalakan lagi.
 *  2. Kalau layanan tidak bisa dinyalakan atau sudah lama tidak mengirim → kirim lokasi sendiri.
 */
class LocationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!LocationSender.sudahLogin(applicationContext)) return Result.success()   // belum login
        if (!hasLocationPermission(applicationContext)) return Result.success()

        if (!LocationService.running) LocationService.start(applicationContext, dariLatar = true)

        // Layanan sehat (baru saja mengirim) → tidak perlu apa-apa
        if (LocationService.running && LocationSender.menitSejakKirimTerakhir(applicationContext) < 20) {
            return Result.success()
        }

        val location = getLocation() ?: return Result.retry()
        return when (LocationSender.kirim(applicationContext, location)) {
            is LocationSender.Hasil.Terkirim -> Result.success()
            LocationSender.Hasil.Gagal -> Result.retry()     // internet putus → dicoba lagi otomatis
            LocationSender.Hasil.Keluar -> Result.failure()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLocation(): Location? {
        val client = LocationServices.getFusedLocationProviderClient(applicationContext)
        val cts = CancellationTokenSource()

        val fresh = withTimeoutOrNull(60_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
                cont.invokeOnCancellation { cts.cancel() }
            }
        }
        if (fresh != null) return fresh

        // Cadangan: lokasi terakhir yang diketahui (maks. 30 menit yang lalu)
        return suspendCancellableCoroutine { cont ->
            client.lastLocation
                .addOnSuccessListener { loc ->
                    val masihBaru = loc != null && System.currentTimeMillis() - loc.time < TimeUnit.MINUTES.toMillis(10)
                    cont.resume(if (masihBaru) loc else null)
                }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    companion object {
        /** Android 10+: tanpa "Izinkan sepanjang waktu", GPS tidak bisa dibaca saat aplikasi tidak dibuka. */
        fun izinLatarBelakang(context: Context): Boolean =
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}

object LocationScheduler {
    private const val PERIODIC = "pwb_lokasi_2jam"      // nama lama dipertahankan → jadwal lama di HP ikut diganti
    /** Penjaga pelacakan tiap 15 menit (minimum Android). */
    const val INTERVAL_MENIT = 15L

    private const val NOW = "pwb_lokasi_sekarang"
    private const val NEAR = "pwb_lokasi_dekat"         // jadwal lama, hanya dibersihkan

    /** Pasang penjaga tiap 15 menit + nyalakan pelacakan (aman dipanggil berkali-kali). */
    fun start(context: Context, dariLatar: Boolean = false) {
        val request = PeriodicWorkRequestBuilder<LocationWorker>(INTERVAL_MENIT, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).apply {
            enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
            cancelUniqueWork(NEAR)
        }
        LocationService.start(context, dariLatar)
        DetakReceiver.jadwalkan(context)
    }

    /** Jalankan penjaga sekarang juga (saat login / buka aplikasi / aplikasi digeser dari daftar terbaru). */
    fun sendNow(context: Context) {
        // Tanpa syarat internet: menyalakan ulang pelacakan tidak perlu internet (lokasi masuk antrean dulu)
        val request = OneTimeWorkRequestBuilder<LocationWorker>().build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }

    /** Hanya saat logout: matikan semua pelacakan. */
    fun stop(context: Context) {
        LocationService.stop(context)
        DetakReceiver.batalkan(context)
        LocationSender.reset(context)
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(PERIODIC)
            cancelUniqueWork(NOW)
            cancelUniqueWork(NEAR)
        }
    }
}
