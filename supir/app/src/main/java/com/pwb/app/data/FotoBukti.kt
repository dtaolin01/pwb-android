package com.pwb.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.core.content.FileProvider
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Foto bukti pengiriman.
 * Foto kamera (3–8 MB) diperkecil di HP dulu (sisi terpanjang 1600 px, JPEG 80% ≈ 200–400 KB)
 * supaya cepat terkirim walau sinyal lemah dan hemat kuota. Website memampatkan lagi sebelum disimpan.
 */
object FotoBukti {

    private const val SISI = 1600
    private const val KUALITAS = 80

    /** true = izin CAMERA ada di manifest tetapi belum diberikan (Android menolak membuka kamera tanpa izin ini). */
    fun perluIzinKamera(context: Context): Boolean {
        val diManifest = runCatching {
            context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
                .requestedPermissions?.contains(android.Manifest.permission.CAMERA) == true
        }.getOrDefault(false)
        return diManifest && androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** File kosong untuk hasil kamera + Uri-nya (lewat FileProvider). */
    fun fileKamera(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "foto").apply { mkdirs() }
        // Bersihkan sisa foto lama
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        val file = File(dir, "bukti_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    /** Foto siap kirim + keterangan yang dicetak website di foto (waktu & lokasi). */
    class Siap(val jpeg: ByteArray, val waktuMs: Long, val lat: Double?, val lng: Double?)

    /**
     * Siapkan foto untuk dikirim.
     * - Kamera: waktu = sekarang, lokasi = GPS HP saat ini.
     * - Galeri: waktu & lokasi dari data foto (EXIF) bila ada; kalau tidak ada, waktu sekarang & GPS saat ini.
     */
    suspend fun siapkan(context: Context, uri: Uri, dariKamera: Boolean): Siap {
        val jpeg = kompres(context, uri)
        var waktu = System.currentTimeMillis()
        var lat: Double? = null
        var lng: Double? = null
        if (!dariKamera) {
            infoExif(context, uri)?.let { (w, ll) ->
                if (w != null) waktu = w
                if (ll != null) { lat = ll.first; lng = ll.second }
            }
        }
        if (lat == null) lokasiSekarang(context)?.let { lat = it.latitude; lng = it.longitude }
        return Siap(jpeg, waktu, lat, lng)
    }

    /** Lokasi GPS HP sekarang (maks. 10 detik), atau lokasi terakhir yang diketahui. */
    @Suppress("MissingPermission")
    suspend fun lokasiSekarang(context: Context): Location? = runCatching {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<Location?> { lanjut ->
                val batal = CancellationTokenSource()
                fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, batal.token)
                    .addOnSuccessListener { lanjut.resume(it) }
                    .addOnFailureListener { lanjut.resume(null) }
                lanjut.invokeOnCancellation { batal.cancel() }
            }
        } ?: suspendCancellableCoroutine<Location?> { lanjut ->
            fused.lastLocation
                .addOnSuccessListener { lanjut.resume(it) }
                .addOnFailureListener { lanjut.resume(null) }
        }
    }.getOrNull()

    /** Waktu (epoch ms) & koordinat dari data EXIF foto galeri. */
    private fun infoExif(context: Context, uri: Uri): Pair<Long?, Pair<Double, Double>?>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                val e = ExifInterface(it)
                val teks = e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: e.getAttribute(ExifInterface.TAG_DATETIME)
                val waktu = teks?.let { t -> SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(t)?.time }
                val ll = FloatArray(2)
                val lokasi = if (e.getLatLong(ll)) ll[0].toDouble() to ll[1].toDouble() else null
                waktu to lokasi
            }
        }.getOrNull()
    }

    /** Baca foto (kamera / galeri), luruskan, perkecil, jadikan JPEG. */
    suspend fun kompres(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val cr = context.contentResolver

        // 1. Ukuran asli saja (tanpa memuat seluruh gambar ke memori)
        val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, batas) }
        if (batas.outWidth <= 0) throw PwbApi.ApiException("Foto tidak bisa dibaca.")

        // 2. Muat versi kecil (kelipatan 2) supaya HP tidak kehabisan memori
        var sample = 1
        while (maxOf(batas.outWidth, batas.outHeight) / (sample * 2) >= SISI) sample *= 2
        var bmp = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw PwbApi.ApiException("Foto tidak bisa dibaca.")

        // 3. Ukuran akhir + putar sesuai orientasi kamera
        val skala = minOf(1f, SISI.toFloat() / maxOf(bmp.width, bmp.height))
        val m = Matrix().apply {
            if (skala < 1f) postScale(skala, skala)
            val putar = sudutExif(context, uri)
            if (putar != 0) postRotate(putar.toFloat())
        }
        if (!m.isIdentity) {
            val baru = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (baru != bmp) bmp.recycle()
            bmp = baru
        }

        ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, KUALITAS, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    private fun sudutExif(context: Context, uri: Uri): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return 0
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    /* ---------- Gambar kecil (thumbnail) dari website, disimpan sementara di memori ---------- */

    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Kunci cache tanpa tanda tangan link (link bisa berubah tiap muat ulang). */
    private fun kunci(url: String) = url.substringBefore('?')

    suspend fun thumbnail(url: String, sisi: Int = 300): Bitmap? {
        cache.get(kunci(url))?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000; readTimeout = 30_000
                }
                val bytes = try { conn.inputStream.use { it.readBytes() } } finally { conn.disconnect() }
                val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, b)
                var s = 1
                while (maxOf(b.outWidth, b.outHeight) / (s * 2) >= sisi) s *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
            }.getOrNull()?.also { cache.put(kunci(url), it) }
        }
    }
}
