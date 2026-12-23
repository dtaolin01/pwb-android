package com.pwb.app.data

import com.pwb.app.ui.home.TrackingMapData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Koneksi ke API website (Laravel di Hostinger).
 * Endpoint ada di routes/api.php website: /api/supir/...
 */
object PwbApi {

    // TODO: ganti kalau domain berbeda. Wajib https.
    const val BASE_URL = "https://putrawijayaberjaya.com/api/supir"

    class ApiException(message: String, val code: Int = 0) : Exception(message) {
        val isUnauthorized get() = code == 401
    }

    data class LoginResult(val token: String, val namaSupir: String, val plat: String)

    data class Pesanan(
        val id: Int,
        val noResi: String,
        val asal: String?,
        val tujuan: String,
        val status: String,
        val statusLabel: String,
        val statusKeterangan: String,
        val namaSupir: String,
        val plat: String,
        val perusahaanTujuan: String,
        val muatan: String,
        val sudahTiba: Boolean,
        val peta: TrackingMapData,
        /** Foto bukti pengiriman yang sudah terkirim. */
        val fotoBukti: List<Foto> = emptyList(),
        val maksFoto: Int = 5,
    )

    data class Foto(val id: Int, val url: String, val waktuLabel: String, val alamat: String? = null)

    private fun daftarFoto(arr: org.json.JSONArray?): List<Foto> =
        (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            arr!!.optJSONObject(i)?.let { Foto(it.optInt("id"), it.optString("url"), it.optString("waktu_label"), it.optStringOrNull("alamat")) }
        }

    suspend fun login(telepon: String, plat: String): LoginResult {
        val json = request("POST", "/login", body = JSONObject().put("telepon", telepon).put("plat", plat))
        return LoginResult(
            token = json.getString("token"),
            namaSupir = json.getJSONObject("supir").optString("nama"),
            plat = json.getJSONObject("truck").optString("plat")
        )
    }

    /** Pesanan aktif saat ini, null kalau admin belum memberi pesanan. */
    suspend fun pesanan(token: String): Pesanan? {
        val json = request("GET", "/pesanan", token)
        val p = json.optJSONObject("pesanan") ?: return null
        return Pesanan(
            id = p.getInt("id"),
            noResi = p.optString("no_resi"),
            asal = p.optStringOrNull("asal"),
            tujuan = p.optString("tujuan"),
            status = p.optString("status"),
            statusLabel = p.optString("status_label"),
            statusKeterangan = p.optString("status_keterangan"),
            namaSupir = p.optStringOrNull("nama_supir") ?: "-",
            plat = p.optStringOrNull("plat") ?: "-",
            perusahaanTujuan = p.optStringOrNull("perusahaan_tujuan") ?: "-",
            muatan = p.optStringOrNull("muatan") ?: "-",
            sudahTiba = p.optBoolean("sudah_tiba", false),
            peta = p.optJSONObject("peta")?.let { TrackingMapData.fromJson(it.toString()) } ?: TrackingMapData(),
            fotoBukti = daftarFoto(p.optJSONArray("foto_bukti")),
            maksFoto = p.optInt("maks_foto", 5),
        )
    }

    /** Balasan server setelah lokasi diterima. */
    data class HasilLokasi(
        /** Kapan lokasi berikutnya perlu dikirim (menit): 15 saat dekat pabrik / tujuan, selain itu 30. */
        val intervalMenit: Int,
        /** false = truk tidak punya pesanan aktif → pelacakan boleh berhenti. */
        val adaPesanan: Boolean,
    )

    suspend fun kirimLokasi(token: String, lat: Double, lng: Double, akurasi: Float?, waktuMillis: Long, kondisi: JSONObject? = null): HasilLokasi {
        val body = JSONObject()
            .put("lat", lat)
            .put("lng", lng)
            .put("waktu", waktuMillis)
        if (akurasi != null) body.put("akurasi", akurasi.toDouble())
        if (kondisi != null) body.put("kondisi", kondisi)
        val json = request("POST", "/lokasi", token, body)
        return HasilLokasi(
            intervalMenit = json.optInt("interval_menit", 30),
            adaPesanan = !json.isNull("pengiriman_id"),
        )
    }

    suspend fun selesaikan(token: String, pesananId: Int) {
        request("POST", "/pesanan/$pesananId/selesai", token, JSONObject())
    }

    /** Kirim foto bukti (JPEG yang sudah dikompres). Balasan: daftar foto terbaru. */
    suspend fun kirimFoto(token: String, pesananId: Int, foto: FotoBukti.Siap): List<Foto> = withContext(Dispatchers.IO) {
        val jpeg = foto.jpeg
        val batas = "----pwb" + System.currentTimeMillis()
        // Isian teks (waktu foto & lokasi) lalu file foto
        val isian = buildString {
            fun tambah(nama: String, nilai: Any?) {
                if (nilai != null) append("--$batas\r\nContent-Disposition: form-data; name=\"$nama\"\r\n\r\n$nilai\r\n")
            }
            tambah("waktu", foto.waktuMs)
            tambah("lat", foto.lat)
            tambah("lng", foto.lng)
        }
        val kepala = (isian + "--$batas\r\nContent-Disposition: form-data; name=\"foto\"; filename=\"bukti.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n").toByteArray()
        val ekor = "\r\n--$batas--\r\n".toByteArray()
        val conn = (URL("$BASE_URL/pesanan/$pesananId/foto").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            // Panjang pasti (bukan chunked): sebagian server PHP tidak membaca upload chunked
            setFixedLengthStreamingMode(kepala.size + jpeg.size + ekor.size)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$batas")
        }
        try {
            conn.outputStream.use { out ->
                out.write(kepala)
                out.write(jpeg)
                out.write(ekor)
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (code !in 200..299) {
                throw ApiException(json?.let { firstError(it) } ?: "Foto gagal dikirim ($code).", code)
            }
            daftarFoto(json?.optJSONArray("foto_bukti"))
        } catch (e: IOException) {
            throw ApiException("Foto gagal dikirim. Periksa sinyal internet lalu coba lagi.")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun hapusFoto(token: String, pesananId: Int, fotoId: Int): List<Foto> =
        daftarFoto(request("DELETE", "/pesanan/$pesananId/foto/$fotoId", token).optJSONArray("foto_bukti"))

    /** Daftarkan token Firebase HP ini (untuk sinyal "bangunkan HP" saat admin membuka peta). */
    suspend fun daftarFcm(token: String, fcmToken: String) {
        request("POST", "/fcm", token, JSONObject().put("token", fcmToken))
    }

    suspend fun logout(token: String) {
        runCatching { request("POST", "/logout", token, JSONObject()) }
    }

    /* ------------------------------------------------------------------ */

    @Volatile
    private var pelacakanBaru: JSONObject? = null

    /** Pengaturan pelacakan terakhir dari server (sekali ambil lalu dikosongkan). */
    fun ambilPelacakanBaru(): JSONObject? = pelacakanBaru.also { pelacakanBaru = null }

    private suspend fun request(
        method: String,
        path: String,
        token: String? = null,
        body: JSONObject? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val conn = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()

            if (code !in 200..299) {
                val msg = json?.let { firstError(it) } ?: when (code) {
                    401 -> "Sesi berakhir, silakan login ulang."
                    429 -> "Terlalu banyak percobaan, tunggu sebentar."
                    in 500..599 -> "Server sedang bermasalah ($code)."
                    else -> "Permintaan gagal ($code)."
                }
                throw ApiException(msg, code)
            }
            if (json == null) throw ApiException("Respon server tidak valid.")
            // Pengaturan pelacakan dari website (lihat location/Konfigurasi.kt)
            json.optJSONObject("pelacakan")?.let { pelacakanBaru = it }
            json
        } catch (e: IOException) {
            throw ApiException("Tidak dapat terhubung ke server. Periksa koneksi internet.")
        } finally {
            conn.disconnect()
        }
    }

    /** Ambil pesan error Laravel: {"message": "...", "errors": {"plat": ["..."]}} */
    private fun firstError(json: JSONObject): String? {
        json.optJSONObject("errors")?.let { errors ->
            errors.keys().asSequence().firstOrNull()?.let { key ->
                errors.optJSONArray(key)?.optString(0)?.let { if (it.isNotBlank()) return it }
            }
        }
        return json.optString("message").ifBlank { null }
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).ifBlank { null }
}
