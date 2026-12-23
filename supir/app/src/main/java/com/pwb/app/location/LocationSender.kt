package com.pwb.app.location

import android.content.Context
import android.location.Location
import com.pwb.app.data.PwbApi
import com.pwb.app.data.SessionStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/**
 * Mengirim titik lokasi ke website. Dipakai bersama oleh [LocationService] (utama)
 * dan [LocationWorker] (cadangan).
 *
 * Setiap titik masuk antrean dulu, lalu antrean dikirim berurutan (titik lama dulu).
 * Kalau internet putus, titik tetap tersimpan di HP (maks. [MAKS_ANTREAN]) dan dikirim
 * dengan jam aslinya begitu online lagi — jadi jejak perjalanan tidak bolong.
 */
object LocationSender {

    sealed class Hasil {
        data class Terkirim(val adaPesanan: Boolean) : Hasil()
        /** Internet putus / server sibuk → titik tetap di antrean. */
        object Gagal : Hasil()
        /** Token tidak berlaku (supir logout / akun diubah admin). */
        object Keluar : Hasil()
    }

    private const val PREFS = "pwb_lokasi"
    private const val KEY_TERAKHIR = "terakhir_kirim"
    private const val KEY_ANTREAN = "antrean"
    private const val MAKS_ANTREAN = 1500   // ±1 hari perjalanan tanpa sinyal

    private val kunci = Any()
    /** Satu pengiriman sekaligus (layanan & penjaga bisa jalan bersamaan) supaya antrean tidak dobel. */
    private val mutexKirim = Mutex()

    fun sudahLogin(context: Context): Boolean = SessionStore(context).token != null

    suspend fun kirim(context: Context, lokasi: Location): Hasil = mutexKirim.withLock { kirimTerkunci(context, lokasi) }

    private suspend fun kirimTerkunci(context: Context, lokasi: Location): Hasil {
        val session = SessionStore(context)
        val token = session.token ?: return Hasil.Keluar

        tambahAntrean(context, lokasi)

        var hasil: Hasil = Hasil.Terkirim(adaPesanan = true)
        while (true) {
            val titik = ambilPertama(context) ?: break
            hasil = try {
                val r = PwbApi.kirimLokasi(
                    token = token,
                    lat = titik.getDouble("lat"),
                    lng = titik.getDouble("lng"),
                    akurasi = if (titik.has("akurasi")) titik.getDouble("akurasi").toFloat() else null,
                    waktuMillis = titik.getLong("waktu"),
                    // Kondisi HP cukup dikirim bersama titik terbaru (bukan tiap titik antrean)
                    kondisi = if (jumlahAntrean(context) <= 1) runCatching { Kesiapan.laporan(context, LocationService.running) }.getOrNull() else null
                )
                hapusPertama(context)
                prefs(context).edit().putLong(KEY_TERAKHIR, System.currentTimeMillis()).apply()
                Konfigurasi.sinkron(context)
                Hasil.Terkirim(r.adaPesanan)
            } catch (e: org.json.JSONException) {
                hapusPertama(context)   // data titik rusak → buang
                continue
            } catch (e: PwbApi.ApiException) {
                if (e.isUnauthorized) {
                    session.clear()
                    LocationScheduler.stop(context)
                    return Hasil.Keluar
                }
                if (e.code in 400..499 && e.code != 408 && e.code != 429) {
                    // Titik ini ditolak server (data tidak valid) → buang, supaya tidak menyumbat antrean
                    hapusPertama(context)
                    continue
                }
                catatGalat(context, e.message ?: "gagal mengirim")
                return Hasil.Gagal   // internet putus / server sibuk → coba lagi nanti; antrean tetap utuh
            }
        }
        catatGalat(context, null)
        return hasil
    }

    /* ---------------- Catatan untuk notifikasi (supaya penyebab masalah terlihat) ---------------- */

    private const val KEY_GALAT = "galat_terakhir"
    private const val KEY_GPS = "gps_terakhir"

    fun catatGalat(context: Context, pesan: String?) {
        prefs(context).edit().apply { if (pesan == null) remove(KEY_GALAT) else putString(KEY_GALAT, pesan) }.apply()
    }

    fun galatTerakhir(context: Context): String? = prefs(context).getString(KEY_GALAT, null)

    /** Dipanggil setiap HP mendapat titik GPS (walau tidak dikirim). */
    fun catatGps(context: Context) = prefs(context).edit().putLong(KEY_GPS, System.currentTimeMillis()).apply()

    fun waktuGpsTerakhir(context: Context): Long = prefs(context).getLong(KEY_GPS, 0L)

    /* ---------------- Antrean (SharedPreferences, JSON) ---------------- */

    private fun bacaAntrean(context: Context): JSONArray =
        runCatching { JSONArray(prefs(context).getString(KEY_ANTREAN, "[]")) }.getOrDefault(JSONArray())

    private fun simpanAntrean(context: Context, a: JSONArray) {
        prefs(context).edit().putString(KEY_ANTREAN, a.toString()).apply()
    }

    private fun tambahAntrean(context: Context, lokasi: Location) = synchronized(kunci) {
        val a = bacaAntrean(context)
        a.put(
            JSONObject()
                .put("lat", lokasi.latitude)
                .put("lng", lokasi.longitude)
                .put("waktu", if (lokasi.time > 0) lokasi.time else System.currentTimeMillis())
                .apply { if (lokasi.hasAccuracy()) put("akurasi", lokasi.accuracy.toDouble()) }
        )
        // Terlalu banyak → buang yang paling lama
        val hasil = if (a.length() > MAKS_ANTREAN) {
            JSONArray().also { b -> for (i in a.length() - MAKS_ANTREAN until a.length()) b.put(a.get(i)) }
        } else a
        simpanAntrean(context, hasil)
    }

    private fun ambilPertama(context: Context): JSONObject? = synchronized(kunci) {
        val a = bacaAntrean(context)
        if (a.length() == 0) null else a.getJSONObject(0)
    }

    private fun hapusPertama(context: Context) = synchronized(kunci) {
        val a = bacaAntrean(context)
        if (a.length() > 0) {
            a.remove(0)
            simpanAntrean(context, a)
        }
    }

    fun jumlahAntrean(context: Context): Int = synchronized(kunci) { bacaAntrean(context).length() }

    /* ---------------- Waktu kirim terakhir ---------------- */

    /** Waktu (epoch ms) lokasi terakhir berhasil terkirim, 0 kalau belum pernah. */
    fun waktuKirimTerakhir(context: Context): Long = prefs(context).getLong(KEY_TERAKHIR, 0L)

    fun menitSejakKirimTerakhir(context: Context): Long {
        val t = waktuKirimTerakhir(context)
        return if (t == 0L) Long.MAX_VALUE else (System.currentTimeMillis() - t) / 60_000L
    }

    fun reset(context: Context) = prefs(context).edit().clear().apply()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
