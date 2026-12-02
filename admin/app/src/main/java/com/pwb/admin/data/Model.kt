package com.pwb.admin.data

import org.json.JSONArray
import org.json.JSONObject

/* Semua data dari API admin. Setiap kelas punya fungsi `dari(json)` untuk membaca jawaban server. */

data class Admin(val id: Int, val nama: String, val pemilik: Boolean) {
    companion object {
        fun dari(o: JSONObject) = Admin(o.optInt("id"), o.optString("nama"), o.optBoolean("pemilik"))
    }
}

/* ======================= Beranda ======================= */

data class Angka(
    val pengirimanAktif: Int,
    val selesaiHariIni: Int,
    val selesaiBulanIni: Int,
    val trukTotal: Int,
    val trukJalan: Int,
    val trukTersedia: Int,
    val pelanggan: Int,
    val pesanBaru: Int,
    val akunMenunggu: Int,
)

data class StatusJumlah(val status: String, val label: String, val warna: String, val jumlah: Int)

data class Peringatan(val jenis: String, val judul: String, val isi: String, val telepon: String?, val pengirimanId: Int?)

data class Ringkasan(
    val admin: Admin,
    val angka: Angka,
    val perStatus: List<StatusJumlah>,
    val peringatan: List<Peringatan>,
    val terbaru: List<PengirimanRingkas>,
    val diperbarui: String,
) {
    companion object {
        fun dari(o: JSONObject): Ringkasan {
            val a = o.optJSONObject("angka") ?: JSONObject()
            return Ringkasan(
                admin = Admin.dari(o.optJSONObject("admin") ?: JSONObject()),
                angka = Angka(
                    pengirimanAktif = a.optInt("pengiriman_aktif"),
                    selesaiHariIni = a.optInt("selesai_hari_ini"),
                    selesaiBulanIni = a.optInt("selesai_bulan_ini"),
                    trukTotal = a.optInt("truk_total"),
                    trukJalan = a.optInt("truk_jalan"),
                    trukTersedia = a.optInt("truk_tersedia"),
                    pelanggan = a.optInt("pelanggan"),
                    pesanBaru = a.optInt("pesan_baru"),
                    akunMenunggu = a.optInt("akun_menunggu"),
                ),
                perStatus = o.optJSONArray("per_status").objek().map {
                    StatusJumlah(it.optString("status"), it.optString("label"), it.optString("warna"), it.optInt("jumlah"))
                },
                peringatan = o.optJSONArray("peringatan").objek().map {
                    Peringatan(it.optString("jenis"), it.optString("judul"), it.optString("isi"), it.teks("telepon"), it.bulat("pengiriman_id"))
                },
                terbaru = o.optJSONArray("terbaru").objek().map { PengirimanRingkas.dari(it) },
                diperbarui = o.optString("diperbarui"),
            )
        }
    }
}

/* ======================= Armada ======================= */

data class PabrikInfo(val nama: String, val lat: Double, val lng: Double, val radius: Double)

data class ArmadaPesanan(
    val id: Int?,
    val noResi: String,
    val status: String,
    val warna: String,
    val muatan: String,
    val pelanggan: String?,
    val rute: String,
)

data class ArmadaTruk(
    val id: Int,
    val plat: String,
    val jenis: String,
    val kapasitas: String,
    val statusLabel: String,
    val statusKode: String,
    val foto: String?,
    val supir: String,
    val telepon: String?,
    val lat: Double?,
    val lng: Double?,
    val waktu: String?,
    val waktuRelatif: String?,
    val lama: Boolean,
    val zona: String?,
    val pesanan: ArmadaPesanan?,
    val waktuMs: Long? = null,
) {
    val adaLokasi get() = lat != null && lng != null
}

data class Armada(
    val pabrik: PabrikInfo?,
    val truk: List<ArmadaTruk>,
    val diperbarui: String,
    val realtime: RealtimeInfo? = null,
) {
    /** Posisi baru dari server realtime (diabaikan bila lebih lama dari yang sudah ada). */
    fun denganLokasi(id: Int, lat: Double, lng: Double, waktuMs: Long): Armada? {
        val lama = truk.firstOrNull { it.id == id } ?: return null
        if ((lama.waktuMs ?: 0L) > waktuMs) return this
        return copy(truk = truk.map {
            if (it.id == id) it.copy(lat = lat, lng = lng, waktuMs = waktuMs, lama = false, waktuRelatif = "baru saja") else it
        })
    }

    companion object {
        fun dari(o: JSONObject) = Armada(
            pabrik = o.optJSONObject("pabrik")?.let { p ->
                val lat = p.angka("lat"); val lng = p.angka("lng")
                if (lat != null && lng != null) PabrikInfo(p.optString("nama", "Pabrik"), lat, lng, p.angka("radius") ?: 300.0) else null
            },
            truk = o.optJSONArray("truk").objek().map { t ->
                ArmadaTruk(
                    id = t.optInt("id"),
                    plat = t.optString("plat"),
                    jenis = t.optString("jenis"),
                    kapasitas = t.optString("kapasitas"),
                    statusLabel = t.optString("status"),
                    statusKode = t.optString("status_kode"),
                    foto = t.teks("foto"),
                    supir = t.optString("supir", "-"),
                    telepon = t.teks("telepon"),
                    lat = t.angka("lat"),
                    lng = t.angka("lng"),
                    waktu = t.teks("waktu"),
                    waktuRelatif = t.teks("waktu_relatif"),
                    lama = t.optBoolean("lama", true),
                    zona = t.teks("zona"),
                    waktuMs = if (t.isNull("waktu_ms")) null else t.optLong("waktu_ms"),
                    pesanan = t.optJSONObject("pesanan")?.let { p ->
                        ArmadaPesanan(
                            id = p.bulat("id"),
                            noResi = p.optString("no_resi"),
                            status = p.optString("status"),
                            warna = p.optString("warna"),
                            muatan = p.optString("muatan"),
                            pelanggan = p.teks("pelanggan"),
                            rute = p.optString("rute"),
                        )
                    },
                )
            },
            diperbarui = o.optString("diperbarui"),
            realtime = o.optJSONObject("realtime")?.let { r ->
                val url = r.teks("url"); val token = r.teks("token")
                if (url != null && token != null) RealtimeInfo(url, token) else null
            },
        )
    }
}

/* ======================= Pengiriman ======================= */

data class PengirimanRingkas(
    val id: Int,
    val noResi: String,
    val pelanggan: String,
    val asal: String,
    val tujuan: String,
    val muatan: String,
    val plat: String?,
    val status: String,
    val statusLabel: String,
    val warna: String,
    val tanggalKirim: String?,
    val diperbarui: String?,
) {
    companion object {
        fun dari(o: JSONObject) = PengirimanRingkas(
            id = o.optInt("id"),
            noResi = o.optString("no_resi"),
            pelanggan = o.optString("pelanggan", "-"),
            asal = o.optString("asal", "-"),
            tujuan = o.optString("tujuan", "-"),
            muatan = o.optString("muatan"),
            plat = o.teks("plat"),
            status = o.optString("status"),
            statusLabel = o.optString("status_label"),
            warna = o.optString("warna"),
            tanggalKirim = o.teks("tanggal_kirim"),
            diperbarui = o.teks("diperbarui"),
        )
    }
}

data class HalamanPengiriman(val data: List<PengirimanRingkas>, val halaman: Int, val halamanAkhir: Int, val total: Int) {
    companion object {
        fun dari(o: JSONObject) = HalamanPengiriman(
            data = o.optJSONArray("data").objek().map { PengirimanRingkas.dari(it) },
            halaman = o.optInt("halaman", 1),
            halamanAkhir = o.optInt("halaman_akhir", 1),
            total = o.optInt("total"),
        )
    }
}

data class Riwayat(val judul: String, val waktu: String?, val lokasi: String?, val selesai: Boolean)

data class PengirimanDetail(
    val ringkas: PengirimanRingkas,
    val pelangganId: Int,
    val truckId: Int?,
    val lewatPabrik: Boolean,
    val rute: String,
    val tanggalKirimIso: String?,
    val estimasiTiba: String?,
    val estimasiTibaIso: String?,
    val jenisTruk: String?,
    val supir: String?,
    val teleponSupir: String?,
    val kontakPelanggan: String?,
    val teleponPelanggan: String?,
    val emailPelanggan: String?,
    val alamatPelanggan: String?,
    val updateTerakhir: String?,
    val updateRelatif: String?,
    val laporanDikirim: String?,
    val suratJalanNo: String?,
    /** Status WhatsApp surat jalan ("Terkirim ke …" / alasan gagal), null = belum pernah dikirim. */
    val suratJalanWa: String?,
    val suratJalanWaOk: Boolean,
    val penjual: String?,
    val barang: List<Barang>,
    /** "Nama · waktu" bila penerima sudah tanda tangan online. */
    val ttdPenerima: String?,
)

/** Satu baris barang di surat jalan. */
data class Barang(val nama: String = "", val kode: String = "", val qty: String = "", val satuan: String = "") {
    fun keJson(): JSONObject = JSONObject()
        .put("nama", nama.trim())
        .put("kode", kode.trim().ifBlank { null } ?: JSONObject.NULL)
        .put("qty", qty.trim().replace(',', '.').ifBlank { null } ?: JSONObject.NULL)
        .put("satuan", satuan.trim().ifBlank { null } ?: JSONObject.NULL)

    /** "500 sak" / "2,5 ton" */
    val jumlah: String get() {
        val q = qty.toDoubleOrNull()?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString().replace('.', ',') } ?: qty
        return listOf(q, satuan).filter { it.isNotBlank() }.joinToString(" ")
    }

    companion object {
        fun dari(o: JSONObject) = Barang(
            nama = o.optString("nama"),
            kode = o.teks("kode") ?: "",
            qty = if (o.isNull("qty")) "" else o.optString("qty"),
            satuan = o.teks("satuan") ?: "",
        )
    }
}

data class DetailPengiriman(
    val p: PengirimanDetail,
    val riwayat: List<Riwayat>,
    /** JSON peta, format sama dengan data-map di website. */
    val petaJson: String,
    /** Jejak GPS sebenarnya: daftar [lat, lng]. */
    val jejak: List<Pair<Double, Double>>,
    val linkTracking: String,
    val linkLaporan: String,
    val linkSuratJalan: String,
    val fotoBukti: List<FotoBukti> = emptyList(),
) {
    companion object {
        fun dari(o: JSONObject): DetailPengiriman {
            val x = o.getJSONObject("pengiriman")
            val jejakArr: JSONArray? = o.optJSONArray("jejak")
            val link = o.optJSONObject("link") ?: JSONObject()
            return DetailPengiriman(
                p = PengirimanDetail(
                    ringkas = PengirimanRingkas.dari(x),
                    pelangganId = x.optInt("pelanggan_id"),
                    truckId = x.bulat("truck_id"),
                    lewatPabrik = x.optBoolean("lewat_pabrik", true),
                    rute = x.optString("rute"),
                    tanggalKirimIso = x.teks("tanggal_kirim_iso"),
                    estimasiTiba = x.teks("estimasi_tiba"),
                    estimasiTibaIso = x.teks("estimasi_tiba_iso"),
                    jenisTruk = x.teks("jenis_truk"),
                    supir = x.teks("supir"),
                    teleponSupir = x.teks("telepon_supir"),
                    kontakPelanggan = x.teks("kontak_pelanggan"),
                    teleponPelanggan = x.teks("telepon_pelanggan"),
                    emailPelanggan = x.teks("email_pelanggan"),
                    alamatPelanggan = x.teks("alamat_pelanggan"),
                    updateTerakhir = x.teks("update_terakhir"),
                    updateRelatif = x.teks("update_relatif"),
                    laporanDikirim = x.teks("laporan_dikirim"),
                    suratJalanNo = x.teks("surat_jalan_no"),
                    suratJalanWa = x.teks("surat_jalan_wa"),
                    suratJalanWaOk = x.optBoolean("surat_jalan_wa_ok"),
                    penjual = x.teks("penjual"),
                    barang = x.optJSONArray("barang").objek().map { Barang.dari(it) },
                    ttdPenerima = x.teks("ttd_penerima"),
                ),
                riwayat = o.optJSONArray("riwayat").objek().map {
                    Riwayat(it.optString("judul"), it.teks("waktu"), it.teks("lokasi"), it.optBoolean("selesai"))
                },
                petaJson = (o.optJSONObject("peta") ?: JSONObject()).toString(),
                jejak = (0 until (jejakArr?.length() ?: 0)).mapNotNull { i ->
                    jejakArr!!.optJSONArray(i)?.let { it.optDouble(0) to it.optDouble(1) }
                },
                linkTracking = link.optString("tracking_publik"),
                linkLaporan = link.optString("laporan_pelanggan"),
                linkSuratJalan = link.optString("surat_jalan"),
                fotoBukti = o.optJSONArray("foto_bukti").objek().map { FotoBukti(it.optInt("id"), it.optString("url"), it.optString("waktu_label"), it.teks("alamat"), it.teks("peta")) },
            )
        }
    }
}

data class OpsiPelanggan(val id: Int, val nama: String, val kota: String?, val adaLokasi: Boolean)
data class OpsiTruk(val id: Int, val plat: String, val jenis: String, val status: String, val statusLabel: String, val supir: String?)
data class OpsiStatus(val kode: String, val label: String, val warna: String)

data class OpsiPengiriman(
    val pelanggan: List<OpsiPelanggan>,
    val truk: List<OpsiTruk>,
    val status: List<OpsiStatus>,
    val resiBaru: String,
    /** Data Barang tersimpan (isian cepat surat jalan) */
    val katalog: List<Barang> = emptyList(),
    /** Penjual yang pernah diisi */
    val penjual: List<String> = emptyList(),
) {
    companion object {
        fun dari(o: JSONObject) = OpsiPengiriman(
            pelanggan = o.optJSONArray("pelanggan").objek().map {
                OpsiPelanggan(it.optInt("id"), it.optString("nama"), it.teks("kota"), it.optBoolean("ada_lokasi"))
            },
            truk = o.optJSONArray("truk").objek().map {
                OpsiTruk(it.optInt("id"), it.optString("plat"), it.optString("jenis"), it.optString("status"), it.optString("status_label"), it.teks("supir"))
            },
            status = o.optJSONArray("status").objek().map { OpsiStatus(it.optString("kode"), it.optString("label"), it.optString("warna")) },
            resiBaru = o.optString("resi_baru"),
            katalog = o.optJSONArray("barang").objek().map { Barang.dari(it) },
            penjual = o.optJSONArray("penjual")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
        )
    }
}

/* ======================= Data master ======================= */

data class Truk(
    val id: Int,
    val plat: String,
    val jenis: String,
    val kapasitasTon: Int,
    val status: String,
    val statusLabel: String,
    val supirId: Int?,
    val supir: String?,
    val teleponSupir: String?,
)

data class OpsiSupir(val id: Int, val nama: String, val truckId: Int?)

data class DataTruk(
    val data: List<Truk>,
    val jenis: List<String>,
    val status: List<Pair<String, String>>,     // kode to label
    val supir: List<OpsiSupir>,
) {
    companion object {
        fun dari(o: JSONObject): DataTruk {
            val jenisArr = o.optJSONArray("jenis")
            return DataTruk(
                data = o.optJSONArray("data").objek().map {
                    Truk(
                        id = it.optInt("id"), plat = it.optString("plat"), jenis = it.optString("jenis"),
                        kapasitasTon = it.optInt("kapasitas_ton"), status = it.optString("status"),
                        statusLabel = it.optString("status_label"), supirId = it.bulat("supir_id"),
                        supir = it.teks("supir"), teleponSupir = it.teks("telepon_supir"),
                    )
                },
                jenis = (0 until (jenisArr?.length() ?: 0)).map { jenisArr!!.optString(it) },
                status = o.optJSONArray("status").objek().map { it.optString("kode") to it.optString("label") },
                supir = o.optJSONArray("supir").objek().map { OpsiSupir(it.optInt("id"), it.optString("nama"), it.bulat("truck_id")) },
            )
        }
    }
}

data class Supir(val id: Int, val nama: String, val telepon: String?, val truk: String?) {
    companion object {
        fun dari(o: JSONObject) = Supir(o.optInt("id"), o.optString("nama"), o.teks("telepon"), o.teks("truk"))
    }
}

data class Pelanggan(
    val id: Int,
    val nama: String,
    val kontak: String,
    val telepon: String?,
    val email: String,
    val alamat: String,
    val kota: String?,
    val adaLokasi: Boolean,
    val jumlahPengiriman: Int,
) {
    companion object {
        fun dari(o: JSONObject) = Pelanggan(
            o.optInt("id"), o.optString("nama"), o.optString("kontak"), o.teks("telepon"), o.optString("email"),
            o.optString("alamat"), o.teks("kota"), o.optBoolean("ada_lokasi"), o.optInt("jumlah_pengiriman"),
        )
    }
}

data class Checker(val id: Int, val nama: String, val telepon: String, val aktif: Boolean) {
    companion object {
        fun dari(o: JSONObject) = Checker(o.optInt("id"), o.optString("nama"), o.optString("telepon"), o.optBoolean("aktif", true))
    }
}

/* ======================= Notifikasi, pesan, akun ======================= */

data class Notif(
    val id: Long,
    val jenis: String,        // status | pesan | akun | gps | terlambat
    val judul: String,
    val isi: String?,
    val pengirimanId: Int?,
    val waktuLabel: String?,
) {
    companion object {
        fun dari(o: JSONObject) = Notif(
            o.optLong("id"), o.optString("jenis"), o.optString("judul"), o.teks("isi"), o.bulat("pengiriman_id"), o.teks("waktu_label"),
        )
    }
}

data class Pesan(
    val id: Int,
    val nama: String,
    val email: String,
    val telepon: String?,
    val subjek: String,
    val isi: String,
    val dibaca: Boolean,
    val waktu: String?,
) {
    companion object {
        fun dari(o: JSONObject) = Pesan(
            o.optInt("id"), o.optString("nama"), o.optString("email"), o.teks("telepon"), o.optString("subjek"),
            o.optString("pesan"), o.optBoolean("dibaca"), o.teks("waktu"),
        )
    }
}

data class Akun(val id: Int, val nama: String, val disetujui: Boolean, val pemilik: Boolean, val waktu: String?)

data class DaftarAkun(val menunggu: List<Akun>, val aktif: List<Akun>) {
    companion object {
        private fun akun(o: JSONObject) = Akun(o.optInt("id"), o.optString("nama"), o.optBoolean("disetujui"), o.optBoolean("pemilik"), o.teks("waktu"))
        fun dari(o: JSONObject) = DaftarAkun(
            o.optJSONArray("menunggu").objek().map { akun(it) },
            o.optJSONArray("aktif").objek().map { akun(it) },
        )
    }
}


/** Foto bukti pengiriman dari aplikasi supir (link gambar bertanda tangan). */
data class FotoBukti(val id: Int, val url: String, val waktuLabel: String, val alamat: String? = null, val peta: String? = null)
