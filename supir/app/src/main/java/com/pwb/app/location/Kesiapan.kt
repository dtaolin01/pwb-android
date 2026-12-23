package com.pwb.app.location

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/**
 * Pemeriksaan semua syarat supaya lokasi truk terkirim terus walau aplikasi ditutup.
 * Dipakai halaman "Cek Pelacakan", tanda peringatan di beranda, dan teks notifikasi.
 */
object Kesiapan {

    enum class Jenis { IZIN_LOKASI, LOKASI_TEPAT, SEPANJANG_WAKTU, GPS_HP, NOTIFIKASI, BATERAI, MULAI_OTOMATIS }

    data class Butir(
        val jenis: Jenis,
        val judul: String,
        val keterangan: String,
        val ok: Boolean,
        /** false = tidak bisa dicek otomatis (mis. "Mulai otomatis" di Vivo); dianggap ok setelah supir menandai. */
        val bisaDicek: Boolean = true,
    )

    private const val PREFS = "pwb_izin"
    private const val KEY_AUTOSTART = "autostart_sudah"

    fun izinLokasi(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Android 12+ bisa memberi lokasi "perkiraan" saja (meleset sampai beberapa km). */
    fun lokasiTepat(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun sepanjangWaktu(c: Context) = LocationWorker.izinLatarBelakang(c)

    fun gpsHpAktif(c: Context): Boolean {
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return true
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    fun notifikasi(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()

    fun bateraiBebas(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(c.packageName)
    }

    /**
     * Kondisi HP yang dilaporkan ke website bersama lokasi, supaya admin bisa melihat di Peta Armada
     * KENAPA lokasi truk berhenti (izin, GPS, penghemat baterai, dsb.).
     */
    fun laporan(c: Context, layanan: Boolean): org.json.JSONObject {
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val versi = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull()
        return org.json.JSONObject()
            .put("izin_latar", sepanjangWaktu(c))
            .put("gps", gpsHpAktif(c))
            .put("baterai_bebas", bateraiBebas(c))
            .put("hemat_daya", pm.isPowerSaveMode)
            .put("layanan", layanan)
            .put("dibatasi", Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && am.isBackgroundRestricted)
            .put("versi", versi ?: "?")
            .put("hp", (Build.MANUFACTURER + " " + Build.MODEL).take(60))
            .put("android", Build.VERSION.RELEASE)
    }

    /** HP yang terkenal mematikan aplikasi di latar belakang → perlu "Mulai otomatis" manual. */
    fun hpAgresif(): Boolean {
        val m = Build.MANUFACTURER.lowercase()
        return listOf("vivo", "oppo", "realme", "xiaomi", "redmi", "poco", "huawei", "honor", "oneplus", "infinix", "tecno", "itel", "asus", "meizu")
            .any { m.contains(it) }
    }

    fun autostartSudah(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTOSTART, false)
    fun tandaiAutostart(c: Context, sudah: Boolean) =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTOSTART, sudah).apply()

    fun periksa(c: Context): List<Butir> = buildList {
        add(Butir(Jenis.IZIN_LOKASI, "Izin lokasi", "Aplikasi boleh membaca lokasi HP", izinLokasi(c)))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Butir(Jenis.LOKASI_TEPAT, "Lokasi tepat", "Pilih \"Lokasi tepat\", bukan \"perkiraan\"", lokasiTepat(c)))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Butir(Jenis.SEPANJANG_WAKTU, "Izinkan sepanjang waktu", "Supaya lokasi terkirim walau aplikasi ditutup", sepanjangWaktu(c)))
        }
        add(Butir(Jenis.GPS_HP, "Lokasi / GPS HP menyala", "Tombol \"Lokasi\" di panel atas HP harus aktif", gpsHpAktif(c)))
        add(Butir(Jenis.NOTIFIKASI, "Notifikasi diizinkan", "Notifikasi \"Pelacakan aktif\" harus terlihat", notifikasi(c)))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            add(Butir(Jenis.BATERAI, "Baterai tidak dibatasi", "Supaya HP tidak mematikan pelacakan", bateraiBebas(c)))
        }
        if (hpAgresif()) {
            add(
                Butir(
                    Jenis.MULAI_OTOMATIS, "Mulai otomatis & latar belakang",
                    "Khusus HP ${Build.MANUFACTURER}: aktifkan Mulai otomatis/Autostart & izinkan aktivitas latar belakang",
                    autostartSudah(c), bisaDicek = false
                )
            )
        }
    }

    fun semuaOk(c: Context) = periksa(c).all { it.ok }

    /** Masalah paling penting (untuk teks notifikasi), null kalau semua beres. */
    fun masalahUtama(c: Context): Butir? = periksa(c).firstOrNull { !it.ok && it.bisaDicek }

    /* ---------------- Halaman pengaturan yang dibuka untuk memperbaiki ---------------- */

    fun intentPengaturanAplikasi(c: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun intentGps() = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun intentNotifikasi(c: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            intentPengaturanAplikasi(c)
        }

    fun intentBaterai(c: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Coba buka halaman "Mulai otomatis" bawaan merek HP; kalau tidak ada, buka info aplikasi. */
    fun bukaAutostart(c: Context) {
        val kandidat = listOf(
            Intent().setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            Intent().setClassName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            Intent().setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            Intent().setClassName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        )
        for (i in kandidat) {
            val ok = runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (ok) return
        }
        runCatching { c.startActivity(intentPengaturanAplikasi(c)) }
    }
}
