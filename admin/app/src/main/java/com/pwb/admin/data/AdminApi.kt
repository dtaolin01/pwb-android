package com.pwb.admin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Koneksi ke API website (Laravel di Hostinger): /api/admin/...
 * Semua fungsi suspend & berjalan di thread IO. Gagal → [ApiException] dengan pesan yang siap ditampilkan.
 */
object AdminApi {

    // TODO: ganti kalau domain berbeda. Wajib https.
    const val SITE = "https://putrawijayaberjaya.com"
    private const val BASE_URL = "$SITE/api/admin"

    class ApiException(message: String, val code: Int = 0) : Exception(message) {
        val isUnauthorized get() = code == 401
    }

    /* ======================= Login ======================= */

    data class LoginResult(val token: String, val admin: Admin, val notifikasiTerakhirId: Long)

    suspend fun login(identifier: String, password: String, perangkat: String): LoginResult {
        val json = request(
            "POST", "/login",
            body = JSONObject().put("identifier", identifier).put("password", password).put("perangkat", perangkat)
        )
        return LoginResult(
            token = json.getString("token"),
            admin = Admin.dari(json.getJSONObject("admin")),
            notifikasiTerakhirId = json.optLong("notifikasi_terakhir_id", 0)
        )
    }

    suspend fun logout(token: String) {
        runCatching { request("POST", "/logout", token, JSONObject()) }
    }

    /* ======================= Beranda & armada ======================= */

    suspend fun ringkasan(token: String) = Ringkasan.dari(request("GET", "/ringkasan", token))

    suspend fun armada(token: String) = Armada.dari(request("GET", "/armada", token))

    /* ======================= Pengiriman ======================= */

    suspend fun daftarPengiriman(token: String, q: String, status: String, halaman: Int): HalamanPengiriman {
        val path = "/pengiriman?q=${enc(q)}&status=${enc(status)}&page=$halaman"
        return HalamanPengiriman.dari(request("GET", path, token))
    }

    suspend fun opsiPengiriman(token: String) = OpsiPengiriman.dari(request("GET", "/pengiriman/opsi", token))

    suspend fun detailPengiriman(token: String, id: Int) = DetailPengiriman.dari(request("GET", "/pengiriman/$id", token))

    /** id = null → buat baru. Mengembalikan pesan sukses dari server. */
    suspend fun simpanPengiriman(token: String, id: Int?, isi: JSONObject): String =
        pesan(if (id == null) request("POST", "/pengiriman", token, isi) else request("PUT", "/pengiriman/$id", token, isi))

    suspend fun selesaikanPengiriman(token: String, id: Int) = pesan(request("POST", "/pengiriman/$id/selesai", token, JSONObject()))

    suspend fun hapusPengiriman(token: String, id: Int) = pesan(request("DELETE", "/pengiriman/$id", token))

    /** Kirim (ulang) surat jalan ke WhatsApp pelanggan lewat website. */
    suspend fun kirimSuratJalan(token: String, id: Int) = pesan(request("POST", "/pengiriman/$id/surat-jalan", token, JSONObject()))

    /* ======================= Data master ======================= */

    suspend fun daftarTruk(token: String) = DataTruk.dari(request("GET", "/truk", token))
    suspend fun daftarSupir(token: String) = request("GET", "/supir", token).optJSONArray("data").objek().map { Supir.dari(it) }
    suspend fun daftarPelanggan(token: String) = request("GET", "/pelanggan", token).optJSONArray("data").objek().map { Pelanggan.dari(it) }
    suspend fun daftarChecker(token: String) = request("GET", "/checker", token).optJSONArray("data").objek().map { Checker.dari(it) }

    /** jenis = truk | supir | pelanggan | checker ; id = null → tambah. */
    suspend fun simpanMaster(token: String, jenis: String, id: Int?, isi: JSONObject): String =
        pesan(if (id == null) request("POST", "/$jenis", token, isi) else request("PUT", "/$jenis/$id", token, isi))

    suspend fun hapusMaster(token: String, jenis: String, id: Int) = pesan(request("DELETE", "/$jenis/$id", token))

    /* ======================= Notifikasi, pesan, akun ======================= */

    /** setelah = null → 60 terbaru; setelah = id → yang lebih baru dari id itu. */
    suspend fun notifikasi(token: String, setelah: Long? = null): List<Notif> =
        request("GET", "/notifikasi" + (setelah?.let { "?setelah=$it" } ?: ""), token)
            .optJSONArray("data").objek().map { Notif.dari(it) }

    suspend fun daftarPesan(token: String) = request("GET", "/pesan", token).optJSONArray("data").objek().map { Pesan.dari(it) }
    suspend fun bacaPesan(token: String, id: Int) { request("POST", "/pesan/$id/baca", token, JSONObject()) }
    suspend fun hapusPesan(token: String, id: Int) = pesan(request("DELETE", "/pesan/$id", token))

    suspend fun daftarAkun(token: String) = DaftarAkun.dari(request("GET", "/akun", token))
    suspend fun setujuiAkun(token: String, id: Int) = pesan(request("POST", "/akun/$id/setujui", token, JSONObject()))
    suspend fun hapusAkun(token: String, id: Int) = pesan(request("DELETE", "/akun/$id", token))

    /* ======================= Inti koneksi ======================= */

    private fun pesan(json: JSONObject) = json.optString("message").ifBlank { "Berhasil." }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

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
                val msg = json?.let { errorPertama(it) } ?: when (code) {
                    401 -> "Sesi berakhir, silakan login ulang."
                    403 -> "Anda tidak punya akses untuk ini."
                    404 -> "Data tidak ditemukan (mungkin sudah dihapus)."
                    429 -> "Terlalu banyak permintaan, tunggu sebentar."
                    in 500..599 -> "Server sedang bermasalah ($code)."
                    else -> "Permintaan gagal ($code)."
                }
                throw ApiException(msg, code)
            }
            json ?: throw ApiException("Respon server tidak valid.")
        } catch (e: IOException) {
            throw ApiException("Tidak dapat terhubung ke server. Periksa koneksi internet.")
        } finally {
            conn.disconnect()
        }
    }

    private fun errorPertama(json: JSONObject): String? {
        json.optJSONObject("errors")?.let { errors ->
            errors.keys().asSequence().firstOrNull()?.let { key ->
                errors.optJSONArray(key)?.optString(0)?.let { if (it.isNotBlank()) return it }
            }
        }
        return json.optString("message").ifBlank { null }
    }
}

/* ======================= Bantuan JSON ======================= */

internal fun JSONArray?.objek(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONObject.teks(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).ifBlank { null }

internal fun JSONObject.angka(key: String): Double? =
    if (!has(key) || isNull(key)) null else optString(key).toDoubleOrNull()

internal fun JSONObject.bulat(key: String): Int? =
    if (!has(key) || isNull(key)) null else optString(key).toIntOrNull()
