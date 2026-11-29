package com.pwb.app.location

import android.content.Context
import com.pwb.app.data.PwbApi

/**
 * Pengaturan pelacakan. Nilainya dikirim server di setiap jawaban API supir
 * (diatur admin di website: halaman "Lokasi Pabrik" → "Pelacakan Aplikasi Supir"),
 * disimpan di HP, dan dipakai [LocationService]. Jadi angka-angka ini bisa diubah
 * TANPA memperbarui aplikasi. Kalau belum pernah menerima dari server, pakai nilai bawaan.
 */
object Konfigurasi {

    private const val PREFS = "pwb_pelacakan"

    /** kunci → nilai bawaan, batas bawah, batas atas (sama dengan App\Support\Pelacakan di website) */
    private val BAWAAN = mapOf(
        "interval_jalan_detik" to Triple(60, 15, 600),
        "jarak_kirim_m" to Triple(50, 10, 1000),
        "menit_detak_jalan" to Triple(5, 1, 60),
        "menit_sampai_diam" to Triple(10, 3, 60),
        "menit_detak_diam" to Triple(15, 5, 120),
        "jarak_bergerak_m" to Triple(100, 30, 1000),
        "akurasi_maks_m" to Triple(500, 50, 5000),
    )

    private fun ambil(context: Context, kunci: String): Int {
        val (bawaan, min, maks) = BAWAAN.getValue(kunci)
        return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(kunci, bawaan).coerceIn(min, maks)
    }

    fun intervalJalanDetik(c: Context) = ambil(c, "interval_jalan_detik")
    fun jarakKirimM(c: Context) = ambil(c, "jarak_kirim_m").toFloat()
    fun menitDetakJalan(c: Context) = ambil(c, "menit_detak_jalan").toLong()
    fun menitSampaiDiam(c: Context) = ambil(c, "menit_sampai_diam").toLong()
    fun menitDetakDiam(c: Context) = ambil(c, "menit_detak_diam").toLong()
    fun jarakBergerakM(c: Context) = ambil(c, "jarak_bergerak_m").toFloat()
    fun akurasiMaksM(c: Context) = ambil(c, "akurasi_maks_m").toFloat()

    /**
     * MODE LIVE (seperti Life360): selama admin membuka peta, server mengirim live_detik (mis. 5)
     * dan HP mengirim lokasi tiap sekian detik. Tanda ini kedaluwarsa sendiri ±2,5 menit setelah
     * jawaban server terakhir, jadi HP tidak boros baterai kalau internet putus di tengah live.
     * 0 = tidak live.
     */
    fun liveDetik(c: Context): Int {
        val p = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (System.currentTimeMillis() > p.getLong(KEY_LIVE_SAMPAI, 0L)) return 0
        return p.getInt(KEY_LIVE, 0).coerceIn(0, 30)
    }

    /** Simpan pengaturan terbaru yang diterima dari server (kalau ada). Aman dipanggil kapan saja. */
    fun sinkron(context: Context) {
        val baru = PwbApi.ambilPelacakanBaru() ?: return
        val edit = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        BAWAAN.keys.forEach { k -> if (baru.has(k)) edit.putInt(k, baru.optInt(k)) }
        if (baru.has("live_detik")) {
            val live = baru.optInt("live_detik")
            edit.putInt(KEY_LIVE, live)
            edit.putLong(KEY_LIVE_SAMPAI, if (live > 0) System.currentTimeMillis() + LIVE_BERLAKU_MS else 0L)
        }
        edit.apply()
        // Nilai Firebase untuk sinyal "bangunkan HP" (diatur admin di website)
        PushFirebase.sinkron(context, baru.optJSONObject("fcm"))
    }

    /** Sinyal Firebase dari website: admin membuka peta → live sekarang juga (tanpa menunggu kiriman berikutnya). */
    fun aktifkanLive(context: Context, detik: Int) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_LIVE, detik.coerceIn(1, 30))
            .putLong(KEY_LIVE_SAMPAI, System.currentTimeMillis() + LIVE_BERLAKU_MS)
            .apply()
    }

    private const val KEY_LIVE = "live_detik"
    private const val KEY_LIVE_SAMPAI = "live_sampai"
    private const val LIVE_BERLAKU_MS = 150_000L
}
