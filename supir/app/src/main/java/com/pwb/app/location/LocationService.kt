package com.pwb.app.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.pwb.app.MainActivity
import com.pwb.app.R
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Pelacakan lokasi "tertanam" seperti Life360: selalu berjalan selama supir login,
 * tanpa perlu membuka aplikasi. Menyala sendiri setelah HP restart / aplikasi diperbarui
 * ([BootReceiver]) dan dijaga [LocationWorker] tiap 15 menit.
 *
 * Mode otomatis supaya real time tapi tetap hemat baterai:
 *  - LIVE  : selama admin membuka Peta Armada, server meminta lokasi tiap 5 detik (lihat Konfigurasi.liveDetik);
 *            ±2 menit setelah peta ditutup kembali ke mode biasa dengan sendirinya.
 *  - JALAN : GPS tiap ±1 menit, lokasi dikirim tiap pindah ≥ 50 m (dan minimal tiap 5 menit).
 *  - DIAM  : setelah 10 menit tidak berpindah, GPS diperjarang (tiap 5 menit, mode hemat),
 *            lokasi dikirim tiap 15 menit sebagai tanda HP masih aktif. Begitu truk bergerak lagi → JALAN.
 *  - HP TIDUR (Doze): GPS berhenti memberi update; alarm [DetakReceiver] tetap membangunkan
 *            layanan tiap ±15 menit untuk mengambil & mengirim 1 titik.
 *  - DIBANGUNKAN: admin membuka peta → website mengirim sinyal Firebase ([PwbFcmService]) →
 *            lokasi langsung dikirim & mode LIVE dimulai, walau aplikasi tertutup / HP tidur.
 * Internet putus → titik disimpan dulu di HP dan dikirim berurutan saat online lagi.
 */
class LocationService : Service() {

    /** Galat tak terduga di pengiriman tidak boleh menutup aplikasi; pelacakan jalan terus. */
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> android.util.Log.w("PWB", "Galat pelacakan", e) }
    )
    private lateinit var client: FusedLocationProviderClient

    private var modeDiam = false
    private var meminta = false
    /** true = dihentikan dengan sengaja (logout / izin dicabut), bukan dimatikan HP. */
    private var dihentikan = false
    /** Interval GPS saat berjalan yang sedang dipakai (untuk tahu kalau pengaturan dari server berubah). */
    private var intervalAktif = 0

    /** Menjaga CPU tetap hidup selama mode live (admin sedang melihat peta), maks. ±2,5 menit per perpanjangan. */
    private var wakeLive: PowerManager.WakeLock? = null

    /** Titik acuan untuk mendeteksi truk diam / bergerak. */
    private var titikAcuan: Location? = null
    private var waktuAcuan = 0L
    /** Titik terakhir yang dikirim (untuk aturan "pindah ≥ 50 m"). */
    private var titikTerkirim: Location? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { olah(it) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        client = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            berhenti()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_DETAK && running) {
            detakSekarang()
            return START_STICKY
        }
        if (intent?.action == ACTION_LIVE && running) {
            liveSekarang()
            return START_STICKY
        }

        // Wajib segera tampilkan notifikasi (maks. 5 detik setelah layanan dimulai)
        val mulai = runCatching {
            ServiceCompat.startForeground(
                this, NOTIF_ID, buatNotifikasi(teksStatus()),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            )
        }
        if (mulai.isFailure || !LocationWorker.hasLocationPermission(this) || !LocationSender.sudahLogin(this)) {
            berhenti()
            return START_NOT_STICKY
        }

        running = true
        dihentikan = false
        if (!meminta) mintaLokasi(diam = false)
        DetakReceiver.jadwalkan(this)   // alarm tetap berbunyi walau HP tidur (Doze)
        if (intent?.action == ACTION_LIVE) liveSekarang()
        if (intent?.action == ACTION_DETAK) detakSekarang()
        return START_STICKY   // dimatikan sistem → Android menyalakannya lagi
    }

    @SuppressLint("MissingPermission")
    private fun mintaLokasi(diam: Boolean) {
        runCatching { client.removeLocationUpdates(callback) }
        val request = if (diam) {
            LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, TimeUnit.MINUTES.toMillis(5))
                .setMinUpdateIntervalMillis(TimeUnit.MINUTES.toMillis(2))
                .build()
        } else {
            val live = Konfigurasi.liveDetik(this)
            val detik = (if (live > 0) live else Konfigurasi.intervalJalanDetik(this)).toLong()
            intervalAktif = detik.toInt()
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, TimeUnit.SECONDS.toMillis(detik))
                // Live: terima tiap update GPS (±detik); biasa: minimal separuh interval
                .setMinUpdateIntervalMillis(TimeUnit.SECONDS.toMillis(if (live > 0) detik else maxOf(10L, detik / 2)))
                .setWaitForAccurateLocation(false)
                .build()
        }
        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            meminta = true
            modeDiam = diam
        } catch (e: SecurityException) {
            berhenti()   // izin lokasi dicabut
        }
    }

    /** Dipanggil di main thread tiap ada lokasi baru dari GPS. */
    private fun olah(lokasi: Location) {
        LocationSender.catatGps(this)
        // Abaikan titik yang sangat tidak akurat (mis. hanya dari BTS saat GPS belum dapat sinyal)
        if (lokasi.hasAccuracy() && lokasi.accuracy > Konfigurasi.akurasiMaksM(this)) return

        val sekarang = System.currentTimeMillis()
        val live = Konfigurasi.liveDetik(this) > 0

        // ---- Deteksi diam / bergerak ----
        val acuan = titikAcuan
        if (acuan == null || lokasi.distanceTo(acuan) > Konfigurasi.jarakBergerakM(this)) {
            titikAcuan = lokasi
            waktuAcuan = sekarang
            if (modeDiam) mintaLokasi(diam = false)          // mulai jalan lagi
        } else if (live) {
            if (modeDiam) mintaLokasi(diam = false)          // ada yang melihat peta → jangan mode hemat
        } else if (!modeDiam && sekarang - waktuAcuan > TimeUnit.MINUTES.toMillis(Konfigurasi.menitSampaiDiam(this))) {
            mintaLokasi(diam = true)                         // sudah 10 menit tidak berpindah
        }

        // ---- Perlu dikirim? ----
        val menitSejak = LocationSender.menitSejakKirimTerakhir(this)
        val pindah = titikTerkirim?.let { lokasi.distanceTo(it) } ?: Float.MAX_VALUE
        val detikSejak = (sekarang - LocationSender.waktuKirimTerakhir(this)) / 1000
        val perluKirim = if (live) {
            // LIVE: kirim tiap update GPS selama bergerak (≥ 5 m); diam di tempat → tetap kirim tiap 30 detik
            pindah >= JARAK_LIVE_M || detikSejak >= 30
        } else if (modeDiam) {
            menitSejak >= Konfigurasi.menitDetakDiam(this) || pindah >= Konfigurasi.jarakBergerakM(this)
        } else {
            pindah >= Konfigurasi.jarakKirimM(this) || menitSejak >= Konfigurasi.menitDetakJalan(this)
        }
        if (!perluKirim) return

        titikTerkirim = lokasi
        kirim(lokasi)
    }

    private fun kirim(lokasi: Location) {
        // CPU tetap hidup sampai pengiriman selesai walau layar mati
        val wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pwb:kirimLokasi")
            .apply { acquire(TimeUnit.SECONDS.toMillis(60)) }

        scope.launch {
            try {
                when (LocationSender.kirim(this@LocationService, lokasi)) {
                    is LocationSender.Hasil.Terkirim -> {
                        perbaruiNotifikasi()
                        // Server memulai / mengakhiri MODE LIVE, atau admin mengubah interval → pakai yang baru
                        withContext(Dispatchers.Main) { sesuaikanInterval(); jagaLive() }
                    }
                    LocationSender.Hasil.Gagal -> perbaruiNotifikasi()   // tersimpan, dikirim saat online
                    LocationSender.Hasil.Keluar -> withContext(Dispatchers.Main) { berhenti() }
                }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
            }
        }
    }

    /** Pasang ulang permintaan GPS bila interval yang seharusnya (live / biasa) berbeda dari yang berjalan. */
    private fun sesuaikanInterval() {
        if (!meminta) return
        val live = Konfigurasi.liveDetik(this)
        val seharusnya = if (live > 0) live else Konfigurasi.intervalJalanDetik(this)
        when {
            live > 0 && modeDiam -> mintaLokasi(diam = false)            // live dimulai saat truk diam
            !modeDiam && seharusnya != intervalAktif -> mintaLokasi(diam = false)
        }
    }

    /**
     * Sinyal Firebase dari website: admin membuka peta. GPS langsung dipercepat ke interval live
     * dan 1 titik diambil & dikirim sekarang juga (tidak menunggu update GPS berikutnya).
     */
    private fun liveSekarang() {
        mintaLokasi(diam = false)
        jagaLive()
        perbaruiNotifikasi()

        val wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pwb:bangun")
            .apply { acquire(TimeUnit.SECONDS.toMillis(60)) }

        scope.launch {
            try {
                val lokasi = ambilLokasiSekarang() ?: return@launch
                titikTerkirim = lokasi
                when (LocationSender.kirim(this@LocationService, lokasi)) {
                    LocationSender.Hasil.Keluar -> withContext(Dispatchers.Main) { berhenti() }
                    else -> perbaruiNotifikasi()
                }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
            }
        }
    }

    /**
     * Selama live, CPU dijaga tetap hidup supaya GPS & pengiriman tidak tertahan saat layar mati.
     * Kunci habis sendiri ±2,5 menit setelah konfirmasi live terakhir dari server, jadi tidak
     * menguras baterai bila peta sudah ditutup atau internet putus.
     */
    private fun jagaLive() {
        if (Konfigurasi.liveDetik(this) > 0) {
            val wl = wakeLive ?: (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pwb:live")
                .apply { setReferenceCounted(false) }
                .also { wakeLive = it }
            wl.acquire(TimeUnit.SECONDS.toMillis(160))
        } else {
            lepasLive()
        }
    }

    private fun lepasLive() {
        wakeLive?.let { if (it.isHeld) it.release() }
    }

    /**
     * Dipanggil alarm [DetakReceiver] tiap ±15 menit. Kalau sudah lama tidak ada lokasi terkirim
     * (HP tidur, GPS tidak memberi update), ambil 1 titik sekarang dan kirim.
     */
    private fun detakSekarang() {
        perbaruiNotifikasi()

        // GPS "macet": layanan hidup tapi tidak ada update lagi (sering terjadi setelah HP tidur lama
        // atau GPS sempat dimatikan-nyalakan) → pasang ulang permintaan lokasi.
        val menitTanpaGps = (System.currentTimeMillis() - LocationSender.waktuGpsTerakhir(this)) / 60_000
        if (!meminta || menitTanpaGps >= (if (modeDiam) 20 else 8)) mintaLokasi(diam = modeDiam && Konfigurasi.liveDetik(this) == 0)

        if (LocationSender.menitSejakKirimTerakhir(this) < 9) return

        val wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pwb:detak")
            .apply { acquire(TimeUnit.SECONDS.toMillis(90)) }

        scope.launch {
            try {
                val lokasi = ambilLokasiSekarang() ?: return@launch
                titikTerkirim = lokasi
                when (LocationSender.kirim(this@LocationService, lokasi)) {
                    LocationSender.Hasil.Keluar -> withContext(Dispatchers.Main) { berhenti() }
                    else -> perbaruiNotifikasi()
                }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun ambilLokasiSekarang(): Location? {
        val cts = CancellationTokenSource()
        val baru = try {
            withTimeoutOrNull(TimeUnit.SECONDS.toMillis(40)) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                        .addOnSuccessListener { cont.resume(it) }
                        .addOnFailureListener { cont.resume(null) }
                    cont.invokeOnCancellation { cts.cancel() }
                }
            }
        } catch (e: SecurityException) {
            null
        }
        if (baru != null) return baru

        // GPS tidak dapat sinyal (mis. di dalam ruangan) → pakai posisi terakhir yang diketahui,
        // dengan jam sekarang sebagai tanda HP masih aktif di tempat itu.
        return try {
            suspendCancellableCoroutine<Location?> { cont ->
                client.lastLocation
                    .addOnSuccessListener { loc -> cont.resume(loc?.let { Location(it).apply { time = System.currentTimeMillis() } }) }
                    .addOnFailureListener { cont.resume(null) }
            }
        } catch (e: SecurityException) {
            null
        }
    }

    private fun berhenti() {
        dihentikan = true
        running = false
        meminta = false
        lepasLive()
        runCatching { client.removeLocationUpdates(callback) }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * Aplikasi digeser/dihapus dari daftar aplikasi terbaru. Di HP biasa layanan tetap jalan;
     * di HP yang agresif (Vivo, Oppo, Xiaomi) prosesnya bisa ikut dimatikan, jadi penjaga
     * dijadwalkan sekarang supaya pelacakan langsung dinyalakan lagi.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        LocationScheduler.sendNow(applicationContext)
        DetakReceiver.jadwalkan(applicationContext, cepat = true)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        running = false
        meminta = false
        lepasLive()
        runCatching { client.removeLocationUpdates(callback) }
        scope.cancel()
        // Dimatikan HP (bukan logout) → nyalakan lagi ±1 menit lagi + penjaga kirim lokasi sekarang
        if (!dihentikan && LocationSender.sudahLogin(applicationContext)) {
            runCatching {
                DetakReceiver.jadwalkan(applicationContext, cepat = true)
                LocationScheduler.sendNow(applicationContext)
            }
        }
        super.onDestroy()
    }

    /* ---------------- Notifikasi ---------------- */

    private fun jam(ms: Long): String? =
        if (ms > 0) SimpleDateFormat("HH.mm", Locale("id")).format(Date(ms)) else null

    /** Teks notifikasi: menunjukkan penyebab kalau lokasi tidak terkirim. */
    private fun teksStatus(): String {
        val kirim = jam(LocationSender.waktuKirimTerakhir(this))
        val gps = jam(LocationSender.waktuGpsTerakhir(this))
        val antre = LocationSender.jumlahAntrean(this)
        val galat = LocationSender.galatTerakhir(this)
        val masalah = Kesiapan.masalahUtama(this)
        return when {
            masalah?.jenis == Kesiapan.Jenis.GPS_HP ->
                "⚠ Lokasi/GPS HP mati. Nyalakan \"Lokasi\" di panel atas HP supaya posisi truk terkirim."
            !LocationWorker.izinLatarBelakang(this) ->
                "⚠ Izin lokasi belum \"Izinkan sepanjang waktu\". Lokasi hanya terkirim saat aplikasi dibuka. Ketuk untuk mengatur."
            masalah != null ->
                "⚠ ${masalah.judul} belum beres. Ketuk untuk memeriksa pelacakan."
            antre > 0 && galat != null ->
                "⚠ Gagal kirim: $galat · $antre lokasi menunggu" + (kirim?.let { " · terakhir terkirim $it" } ?: "")
            else ->
                "Lokasi aktif · terkirim ${kirim ?: "-"} · GPS ${gps ?: "belum ada"}"
        }
    }

    private fun perbaruiNotifikasi() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ID, buatNotifikasi(teksStatus())) }
    }

    private fun buatNotifikasi(teks: String): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "Pelacakan lokasi", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tampil selama pelacakan lokasi truk aktif"
                setShowBadge(false)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        // Izin "sepanjang waktu" belum ada → ketuk notifikasi langsung ke pengaturan izin aplikasi
        val tujuan = if (!Kesiapan.gpsHpAktif(this)) {
            Kesiapan.intentGps()
        } else if (!LocationWorker.izinLatarBelakang(this)) {
            Kesiapan.intentPengaturanAplikasi(this)
        } else {
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val buka = PendingIntent.getActivity(this, 0, tujuan, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif_lokasi)
            .setContentTitle("PWB Supir · Pelacakan aktif")
            .setContentText(teks)
            .setStyle(NotificationCompat.BigTextStyle().bigText(teks))
            .setContentIntent(buka)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val CHANNEL = "pelacakan"
        private const val NOTIF_ID = 2001
        private const val ACTION_STOP = "com.pwb.app.STOP_PELACAKAN"
        private const val ACTION_DETAK = "com.pwb.app.DETAK_PELACAKAN"
        private const val ACTION_LIVE = "com.pwb.app.LIVE_PELACAKAN"
        /** Mode live: kirim tiap truk berpindah ≥ 5 m (kira-kira tiap update GPS saat jalan). */
        private const val JARAK_LIVE_M = 5f

        // Jarak & interval pelacakan diatur dari website → lihat Konfigurasi.kt

        /** true selama layanan pelacakan berjalan. */
        @Volatile
        var running = false
            private set

        /**
         * Nyalakan pelacakan. Aman dipanggil berkali-kali dan dari latar belakang:
         * kalau Android menolak (Android 12+ tanpa pengecualian baterai), diabaikan dan
         * [LocationWorker] tetap mengirim lokasi sebagai cadangan.
         */
        fun start(context: Context, dariLatar: Boolean = false) {
            if (!LocationWorker.hasLocationPermission(context) || !LocationSender.sudahLogin(context)) return
            // Dari latar belakang (HP restart, alarm, penjaga) tanpa izin "sepanjang waktu", Android pasti
            // menolak layanan lokasi; memaksanya bisa membuat aplikasi tertutup sendiri di beberapa HP.
            if (dariLatar && !LocationWorker.izinLatarBelakang(context)) return
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, LocationService::class.java))
            }
        }

        /**
         * Dipanggil sinyal Firebase (admin membuka peta). Pesan prioritas tinggi memberi izin
         * sementara untuk menyalakan layanan dari latar belakang, jadi layanan yang sempat
         * dimatikan HP pun ikut menyala lagi.
         */
        fun bangunkan(context: Context) {
            if (!LocationWorker.hasLocationPermission(context) || !LocationSender.sudahLogin(context)) return
            val intent = Intent(context, LocationService::class.java).setAction(ACTION_LIVE)
            val ok = runCatching {
                if (running) context.startService(intent)
                else if (LocationWorker.izinLatarBelakang(context)) ContextCompat.startForegroundService(context, intent)
                else error("tanpa izin lokasi sepanjang waktu")
            }.isSuccess
            if (!ok) LocationScheduler.sendNow(context)   // cadangan: kirim 1 titik lewat penjaga
        }

        /**
         * Sinyal Firebase "detak" dari website (lokasi truk sudah lama tidak masuk): nyalakan lagi
         * layanan bila sempat dimatikan HP, lalu ambil & kirim 1 titik. Tanpa mode live (hemat baterai).
         */
        fun bangunkanDetak(context: Context) {
            if (!LocationWorker.hasLocationPermission(context) || !LocationSender.sudahLogin(context)) return
            val intent = Intent(context, LocationService::class.java).setAction(ACTION_DETAK)
            val ok = runCatching {
                if (running) context.startService(intent)
                else if (LocationWorker.izinLatarBelakang(context)) ContextCompat.startForegroundService(context, intent)
                else error("tanpa izin lokasi sepanjang waktu")
            }.isSuccess
            if (!ok) LocationScheduler.sendNow(context)
        }

        /** Minta layanan yang sedang berjalan mengambil & mengirim lokasi sekarang (dari alarm detak). */
        fun detak(context: Context) {
            runCatching {
                context.startService(Intent(context, LocationService::class.java).setAction(ACTION_DETAK))
            }.onFailure { LocationScheduler.sendNow(context) }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, LocationService::class.java).setAction(ACTION_STOP))
            }.onFailure { context.stopService(Intent(context, LocationService::class.java)) }
        }
    }
}
