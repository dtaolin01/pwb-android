package com.pwb.admin.ui.master

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.Checker
import com.pwb.admin.data.OpsiSupir
import com.pwb.admin.data.Pelanggan
import com.pwb.admin.data.Supir
import com.pwb.admin.data.Truk
import com.pwb.admin.ui.komponen.Isian
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.Konfirmasi
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.Pilihan
import com.pwb.admin.ui.komponen.TombolUtama
import com.pwb.admin.ui.komponen.rememberMuat
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Kerangka formulir data master: kepala, isi, pesan galat, tombol Simpan, tombol Hapus (saat mengubah).
 * jenisApi = truk | supir | pelanggan | checker
 */
@Composable
private fun KerangkaForm(
    judul: String,
    jenisApi: String,
    id: Int?,
    namaData: String,
    buatIsi: () -> JSONObject?,
    galatLokal: String?,
    isi: @Composable ColumnScope.() -> Unit,
) {
    val sesi = LocalSesi.current
    val scope = rememberCoroutineScope()
    var menyimpan by remember { mutableStateOf(false) }
    var galat by remember { mutableStateOf<String?>(null) }
    var tanyaHapus by remember { mutableStateOf(false) }

    fun kirim(aksi: suspend () -> String) {
        scope.launch {
            menyimpan = true
            try {
                sesi.info(aksi())
                sesi.dataBerubah()
                sesi.tutup()
            } catch (e: AdminApi.ApiException) {
                if (e.isUnauthorized) sesi.keluar(e.message) else galat = e.message
            } finally {
                menyimpan = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar(judul, if (id == null) "Data baru" else namaData, onKembali = sesi.tutup) {
            if (id != null) {
                IconButton(onClick = { tanyaHapus = true }) { Icon(Icons.Filled.Delete, "Hapus", tint = Color.White) }
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
            Kartu(content = isi)
            val tampilGalat = galat ?: galatLokal
            if (tampilGalat != null) {
                Spacer(Modifier.height(12.dp))
                Text(tampilGalat, color = PwbRed, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
            TombolUtama(if (id == null) "Simpan" else "Simpan perubahan", {
                val data = buatIsi()
                if (data != null) {
                    galat = null
                    kirim { AdminApi.simpanMaster(sesi.token, jenisApi, id, data) }
                }
            }, ikon = Icons.Filled.Save, memuat = menyimpan)
            Spacer(Modifier.height(24.dp).navigationBarsPadding())
        }
    }

    if (tanyaHapus && id != null) {
        Konfirmasi(
            "Hapus $namaData?", "Data yang dihapus tidak bisa dikembalikan.", "Hapus",
            onYa = { tanyaHapus = false; kirim { AdminApi.hapusMaster(sesi.token, jenisApi, id) } },
            onBatal = { tanyaHapus = false }, bahaya = true
        )
    }
}

/* ============================ Truk ============================ */

@Composable
fun FormTruk(truk: Truk?) {
    val sesi = LocalSesi.current
    val m = rememberMuat { AdminApi.daftarTruk(it) }      // untuk pilihan jenis, status, supir

    var plat by remember { mutableStateOf(truk?.plat ?: "") }
    var jenis by remember { mutableStateOf(truk?.jenis) }
    var kapasitas by remember { mutableStateOf(truk?.kapasitasTon?.toString() ?: "") }
    var status by remember { mutableStateOf(truk?.status ?: "tersedia") }
    var supirId by remember { mutableStateOf(truk?.supirId) }
    var galat by remember { mutableStateOf<String?>(null) }

    val d = m.data
    if (d == null) {
        Column(Modifier.fillMaxSize().background(PwbBg)) {
            KepalaLayar(if (truk == null) "Tambah Truk" else "Ubah Truk", onKembali = sesi.tutup)
            val g = m.gagal
            if (g != null) com.pwb.admin.ui.komponen.Gagal(g, { m.ulang() }) else com.pwb.admin.ui.komponen.Memuat()
        }
    } else {
        KerangkaForm(
            judul = if (truk == null) "Tambah Truk" else "Ubah Truk",
            jenisApi = "truk", id = truk?.id, namaData = truk?.plat ?: "",
            galatLokal = galat,
            buatIsi = {
                val kap = kapasitas.toIntOrNull()
                when {
                    plat.isBlank() -> { galat = "Isi nomor polisi."; null }
                    jenis == null -> { galat = "Pilih jenis truk."; null }
                    kap == null || kap < 1 -> { galat = "Isi kapasitas (ton) dengan angka."; null }
                    else -> {
                        galat = null
                        JSONObject().put("plat", plat.trim()).put("jenis", jenis).put("kapasitas_ton", kap)
                            .put("status", status).put("supir_id", supirId ?: JSONObject.NULL)
                    }
                }
            }
        ) {
            Isian(plat, { plat = it.uppercase() }, "Nomor polisi", petunjuk = "KT 1234 AB", wajib = true)
            Pilihan("Jenis truk", jenis, d.jenis, { it }, { jenis = it }, wajib = true)
            Isian(kapasitas, { kapasitas = it.filter(Char::isDigit) }, "Kapasitas (ton)", petunjuk = "25", keyboard = KeyboardType.Number, wajib = true)
            Pilihan(
                "Status", d.status.firstOrNull { it.first == status }, d.status, { it.second }, { status = it?.first ?: "tersedia" }
            )
            // Supir yang belum memegang truk lain (atau supir truk ini sendiri)
            val bebas = d.supir.filter { it.truckId == null || it.truckId == truk?.id }
            Pilihan<OpsiSupir>(
                "Supir", bebas.firstOrNull { it.id == supirId }, bebas, { it.nama }, { supirId = it?.id },
                kosongBoleh = "Belum ada supir"
            )
            Text("Foto truk bisa diunggah dari website.", fontSize = 12.sp, color = PwbTextSecondary)
        }
    }
}

/* ============================ Supir ============================ */

@Composable
fun FormSupir(supir: Supir?) {
    var nama by remember { mutableStateOf(supir?.nama ?: "") }
    var telepon by remember { mutableStateOf(supir?.telepon ?: "") }
    var galat by remember { mutableStateOf<String?>(null) }

    KerangkaForm(
        judul = if (supir == null) "Tambah Supir" else "Ubah Supir",
        jenisApi = "supir", id = supir?.id, namaData = supir?.nama ?: "",
        galatLokal = galat,
        buatIsi = {
            if (nama.isBlank()) { galat = "Isi nama supir."; null }
            else { galat = null; JSONObject().put("nama", nama.trim()).put("telepon", telepon.trim().ifBlank { null } ?: JSONObject.NULL) }
        }
    ) {
        Isian(nama, { nama = it }, "Nama supir", wajib = true)
        Isian(
            telepon, { telepon = it }, "Nomor telepon", petunjuk = "0812 3456 7890", keyboard = KeyboardType.Phone,
            keterangan = "Dipakai supir untuk login aplikasi PWB Supir (bersama plat truk)."
        )
    }
}

/* ============================ Pelanggan ============================ */

@Composable
fun FormPelanggan(pelanggan: Pelanggan?) {
    var nama by remember { mutableStateOf(pelanggan?.nama ?: "") }
    var kontak by remember { mutableStateOf(pelanggan?.kontak ?: "") }
    var telepon by remember { mutableStateOf(pelanggan?.telepon ?: "") }
    var email by remember { mutableStateOf(pelanggan?.email ?: "") }
    var alamat by remember { mutableStateOf(pelanggan?.alamat ?: "") }
    var galat by remember { mutableStateOf<String?>(null) }

    KerangkaForm(
        judul = if (pelanggan == null) "Tambah Pelanggan" else "Ubah Pelanggan",
        jenisApi = "pelanggan", id = pelanggan?.id, namaData = pelanggan?.nama ?: "",
        galatLokal = galat,
        buatIsi = {
            when {
                nama.isBlank() || kontak.isBlank() || email.isBlank() || alamat.isBlank() -> { galat = "Lengkapi semua isian bertanda *."; null }
                else -> {
                    galat = null
                    JSONObject().put("nama", nama.trim()).put("kontak", kontak.trim()).put("email", email.trim())
                        .put("alamat", alamat.trim()).put("telepon", telepon.trim().ifBlank { null } ?: JSONObject.NULL)
                }
            }
        }
    ) {
        Isian(nama, { nama = it }, "Nama perusahaan", petunjuk = "PT Maju Jaya", wajib = true)
        Isian(kontak, { kontak = it }, "Nama kontak", petunjuk = "Bapak Andi", wajib = true)
        Isian(telepon, { telepon = it }, "No. WhatsApp", petunjuk = "0812 3456 7890", keyboard = KeyboardType.Phone,
            keterangan = "Untuk mengirim laporan & link tracking lewat WhatsApp.")
        Isian(email, { email = it }, "Email", petunjuk = "nama@perusahaan.com", keyboard = KeyboardType.Email, wajib = true)
        Isian(alamat, { alamat = it }, "Alamat", baris = 3, wajib = true,
            keterangan = "Titik lokasi tujuan dicari otomatis dari alamat ini. Kalau tidak ketemu, atur titiknya di website.")
        if (pelanggan != null && !pelanggan.adaLokasi) {
            Text("Lokasi pelanggan ini belum ditemukan.", color = PwbRed, fontSize = 12.5.sp)
        }
    }
}

/* ============================ Checker ============================ */

@Composable
fun FormChecker(checker: Checker?) {
    var nama by remember { mutableStateOf(checker?.nama ?: "") }
    var telepon by remember { mutableStateOf(checker?.telepon ?: "") }
    var pin by remember { mutableStateOf("") }
    var aktif by remember { mutableStateOf(checker?.aktif ?: true) }
    var galat by remember { mutableStateOf<String?>(null) }

    KerangkaForm(
        judul = if (checker == null) "Tambah Checker" else "Ubah Checker",
        jenisApi = "checker", id = checker?.id, namaData = checker?.nama ?: "",
        galatLokal = galat,
        buatIsi = {
            when {
                nama.isBlank() || telepon.isBlank() -> { galat = "Isi nama dan nomor telepon."; null }
                checker == null && pin.length < 4 -> { galat = "PIN minimal 4 angka."; null }
                pin.isNotEmpty() && pin.length < 4 -> { galat = "PIN minimal 4 angka."; null }
                else -> {
                    galat = null
                    JSONObject().put("nama", nama.trim()).put("telepon", telepon.trim()).put("aktif", aktif)
                        .apply { if (pin.isNotEmpty()) put("pin", pin) }
                }
            }
        }
    ) {
        Isian(nama, { nama = it }, "Nama petugas", wajib = true)
        Isian(telepon, { telepon = it }, "Nomor telepon (login)", keyboard = KeyboardType.Phone, wajib = true)
        Isian(
            pin, { pin = it.filter(Char::isDigit).take(8) },
            if (checker == null) "PIN (4–8 angka)" else "PIN baru (kosongkan bila tidak diganti)",
            keyboard = KeyboardType.NumberPassword, wajib = checker == null
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Akun aktif", fontWeight = FontWeight.Bold, color = PwbText)
                Text("Nonaktif = tidak bisa login aplikasi Checker", fontSize = 12.5.sp, color = PwbTextSecondary)
            }
            Switch(checked = aktif, onCheckedChange = { aktif = it }, colors = SwitchDefaults.colors(checkedTrackColor = PwbNavy))
        }
    }
}

@Suppress("unused")
private val Sudut = RoundedCornerShape(12.dp)
