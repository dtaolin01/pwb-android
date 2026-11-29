package com.pwb.checker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Koneksi ke API website (Laravel di Hostinger): /api/checker/...
 */
object CheckerApi {

    // TODO: ganti kalau domain berbeda. Wajib https.
    const val BASE_URL = "https://putrawijayaberjaya.com/api/checker"

    class ApiException(message: String, val code: Int = 0) : Exception(message) {
        val isUnauthorized get() = code == 401
    }

    data class LoginResult(val token: String, val nama: String, val notifikasiTerakhirId: Long)

    data class Pabrik(
        val diatur: Boolean,
        val nama: String,
        val lat: Double?,
        val lng: Double?,
        val radiusPabrikM: Int,
        val jarakDekatM: Int
    )

    data class Pesanan(
        val noResi: String,
        val statusLabel: String,
        val muatan: String,
        val perusahaanTujuan: String?,
        val penjual: String? = null,
        /** Barang yang akan dimuat, jumlah sudah siap tampil ("500 sak"). */
        val barang: List<Barang> = emptyList()
    )

    data class Barang(val nama: String, val kode: String?, val jumlah: String?)

    data class Truk(
        val truckId: Int,
        val plat: String,
        val jenis: String,
        val namaSupir: String,
        val teleponSupir: String?,
        val lat: Double,
        val lng: Double,
        val jarakLabel: String,
        val diperbaruiLabel: String,
        val pesanan: Pesanan?
    )

    data class DaftarTruk(val pabrik: Pabrik, val diPabrik: List<Truk>, val mendekati: List<Truk>)

    data class Notifikasi(
        val id: Long,
        val jenis: String,          // mendekati | tiba | keluar
        val judul: String,
        val pesan: String,
        val waktuLabel: String
    )

    data class DaftarNotifikasi(val data: List<Notifikasi>, val terakhirId: Long)

    suspend fun login(telepon: String, pin: String): LoginResult {
        val json = request("POST", "/login", body = JSONObject().put("telepon", telepon).put("pin", pin))
        return LoginResult(
            token = json.getString("token"),
            nama = json.getJSONObject("checker").optString("nama"),
            notifikasiTerakhirId = json.optLong("notifikasi_terakhir_id", 0)
        )
    }

    suspend fun truk(token: String): DaftarTruk {
        val json = request("GET", "/truk", token)
        val p = json.getJSONObject("pabrik")
        fun list(key: String): List<Truk> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { i ->
                val t = arr.getJSONObject(i)
                Truk(
                    truckId = t.getInt("truck_id"),
                    plat = t.optString("plat"),
                    jenis = t.optString("jenis"),
                    namaSupir = t.optString("nama_supir", "-"),
                    teleponSupir = t.optStringOrNull("telepon_supir"),
                    lat = t.getDouble("lat"),
                    lng = t.getDouble("lng"),
                    jarakLabel = t.optString("jarak_label"),
                    diperbaruiLabel = t.optString("diperbarui_label"),
                    pesanan = t.optJSONObject("pesanan")?.let { ps ->
                        Pesanan(
                            noResi = ps.optString("no_resi"),
                            statusLabel = ps.optString("status_label"),
                            muatan = ps.optString("muatan"),
                            perusahaanTujuan = ps.optStringOrNull("perusahaan_tujuan"),
                            penjual = ps.optStringOrNull("penjual"),
                            barang = ps.optJSONArray("barang")?.let { arr ->
                                (0 until arr.length()).mapNotNull { j ->
                                    arr.optJSONObject(j)?.let { b ->
                                        Barang(b.optString("nama"), b.optStringOrNull("kode"), b.optStringOrNull("jumlah"))
                                    }
                                }
                            } ?: emptyList()
                        )
                    }
                )
            }
        }
        return DaftarTruk(
            pabrik = Pabrik(
                diatur = p.optBoolean("diatur"),
                nama = p.optString("nama", "Pabrik"),
                lat = if (p.isNull("lat")) null else p.getDouble("lat"),
                lng = if (p.isNull("lng")) null else p.getDouble("lng"),
                radiusPabrikM = p.optInt("radius_pabrik", 300),
                jarakDekatM = p.optInt("jarak_dekat_m", 5000)
            ),
            diPabrik = list("di_pabrik"),
            mendekati = list("mendekati")
        )
    }

    /** setelah = null → riwayat 50 terakhir; setelah = id → notifikasi yang lebih baru. */
    suspend fun notifikasi(token: String, setelah: Long? = null): DaftarNotifikasi {
        val json = request("GET", "/notifikasi" + (setelah?.let { "?setelah=$it" } ?: ""), token)
        val arr = json.optJSONArray("data")
        val data = (0 until (arr?.length() ?: 0)).map { i ->
            val n = arr!!.getJSONObject(i)
            Notifikasi(
                id = n.getLong("id"),
                jenis = n.optString("jenis"),
                judul = n.optString("judul"),
                pesan = n.optString("pesan"),
                waktuLabel = n.optString("waktu_label")
            )
        }
        return DaftarNotifikasi(data, json.optLong("terakhir_id", 0))
    }

    suspend fun logout(token: String) {
        runCatching { request("POST", "/logout", token, JSONObject()) }
    }

    /* ------------------------------------------------------------------ */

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
            json ?: throw ApiException("Respon server tidak valid.")
        } catch (e: IOException) {
            throw ApiException("Tidak dapat terhubung ke server. Periksa koneksi internet.")
        } finally {
            conn.disconnect()
        }
    }

    private fun firstError(json: JSONObject): String? {
        json.optJSONObject("errors")?.let { errors ->
            errors.keys().asSequence().firstOrNull()?.let { key ->
                errors.optJSONArray(key)?.optString(0)?.let { if (it.isNotBlank()) return it }
            }
        }
        return json.optString("message").ifBlank { null }
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).ifBlank { null }
}
