package com.pwb.admin.ui.pengiriman

import android.app.DatePickerDialog
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.text.input.KeyboardType
import com.pwb.admin.data.Barang
import com.pwb.admin.ui.komponen.TombolAksi
import org.json.JSONArray
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.OpsiPelanggan
import com.pwb.admin.data.OpsiPengiriman
import com.pwb.admin.data.OpsiStatus
import com.pwb.admin.data.OpsiTruk
import com.pwb.admin.ui.komponen.Gagal
import com.pwb.admin.ui.komponen.Isian
import com.pwb.admin.ui.komponen.JudulBagian
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.Memuat
import com.pwb.admin.ui.komponen.Pilihan
import com.pwb.admin.ui.komponen.TombolUtama
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbLine
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbSky
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** id = null → pengiriman baru. */
@Composable
fun FormPengirimanScreen(id: Int?) {
    val sesi = LocalSesi.current
    val scope = rememberCoroutineScope()

    var opsi by remember { mutableStateOf<OpsiPengiriman?>(null) }
    var gagalMuat by remember { mutableStateOf<String?>(null) }
    var versi by remember { mutableStateOf(0) }

    // Isian
    var noResi by remember { mutableStateOf("") }
    var pelanggan by remember { mutableStateOf<OpsiPelanggan?>(null) }
    var truk by remember { mutableStateOf<OpsiTruk?>(null) }
    var muatan by remember { mutableStateOf("") }
    var lewatPabrik by remember { mutableStateOf(true) }
    var tanggalKirim by remember { mutableStateOf(hariIni(0)) }
    var estimasi by remember { mutableStateOf(hariIni(1)) }
    var status by remember { mutableStateOf<OpsiStatus?>(null) }
    var asal by remember { mutableStateOf("") }
    var tujuan by remember { mutableStateOf("") }
    // Isian surat jalan
    var penjual by remember { mutableStateOf("") }
    val barang = remember { mutableStateListOf(Barang()) }

    var menyimpan by remember { mutableStateOf(false) }
    var galat by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(versi) {
        try {
            val o = AdminApi.opsiPengiriman(sesi.token)
            if (id != null) {
                val d = AdminApi.detailPengiriman(sesi.token, id).p
                noResi = d.ringkas.noResi
                pelanggan = o.pelanggan.firstOrNull { it.id == d.pelangganId }
                truk = o.truk.firstOrNull { it.id == d.truckId }
                muatan = d.ringkas.muatan
                lewatPabrik = d.lewatPabrik
                tanggalKirim = d.tanggalKirimIso ?: hariIni(0)
                estimasi = d.estimasiTibaIso ?: ""
                status = o.status.firstOrNull { it.kode == d.ringkas.status }
                asal = d.ringkas.asal.takeIf { it != "-" } ?: ""
                tujuan = d.ringkas.tujuan.takeIf { it != "-" } ?: ""
                penjual = d.penjual ?: ""
                barang.clear()
                barang.addAll(d.barang.ifEmpty { listOf(Barang()) })
            }
            opsi = o
            gagalMuat = null
        } catch (e: AdminApi.ApiException) {
            if (e.isUnauthorized) sesi.keluar(e.message) else gagalMuat = e.message
        }
    }

    fun simpan() {
        val p = pelanggan
        if (p == null) { galat = "Pilih pelanggan dulu."; return }
        val daftarBarang = barang.filter { it.nama.isNotBlank() || it.kode.isNotBlank() || it.qty.isNotBlank() }
        if (daftarBarang.any { it.nama.isBlank() }) { galat = "Nama barang wajib diisi."; return }
        if (daftarBarang.any { it.qty.isNotBlank() && it.qty.trim().replace(',', '.').toDoubleOrNull() == null }) { galat = "Qty barang harus berupa angka."; return }
        if (muatan.isBlank() && daftarBarang.isEmpty()) { galat = "Isi muatan atau daftar barang dulu."; return }
        galat = null
        val isi = JSONObject()
            .put("pelanggan_id", p.id)
            .put("truck_id", truk?.id ?: JSONObject.NULL)
            .put("muatan", muatan.trim())
            .put("lewat_pabrik", lewatPabrik)
            .put("tanggal_kirim", tanggalKirim)
            .put("estimasi_tiba", estimasi.ifBlank { null } ?: JSONObject.NULL)
            .put("no_resi", noResi.trim().ifBlank { null } ?: JSONObject.NULL)
            .put("asal", asal.trim().ifBlank { null } ?: JSONObject.NULL)
            .put("tujuan", tujuan.trim().ifBlank { null } ?: JSONObject.NULL)
            .put("penjual", penjual.trim().ifBlank { null } ?: JSONObject.NULL)
            .put("barang", JSONArray().apply { daftarBarang.forEach { put(it.keJson()) } })
        status?.let { isi.put("status", it.kode) }

        scope.launch {
            menyimpan = true
            try {
                sesi.info(AdminApi.simpanPengiriman(sesi.token, id, isi))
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
        KepalaLayar(if (id == null) "Pengiriman Baru" else "Ubah Pengiriman", if (id == null) "Lengkapi data di bawah" else noResi, onKembali = sesi.tutup)

        val o = opsi
        when {
            o == null && gagalMuat != null -> Gagal(gagalMuat ?: "", { versi++ })
            o == null -> Memuat()
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)
            ) {
                JudulBagian("Pesanan")
                Kartu {
                    Pilihan(
                        "Pelanggan", pelanggan, o.pelanggan, { it.nama }, { pelanggan = it },
                        subTeks = { (it.kota ?: "") + if (!it.adaLokasi) " · lokasi belum diatur" else "" }, wajib = true
                    )
                    Isian(muatan, { muatan = it }, "Muatan", petunjuk = "Kosongkan: otomatis dari daftar barang")
                    Pilihan(
                        "Truk", truk, o.truk, { "${it.plat} · ${it.jenis}" }, { truk = it },
                        subTeks = { (it.supir ?: "Tanpa supir") + " · " + it.statusLabel },
                        kosongBoleh = "Belum ditentukan"
                    )
                    if (truk?.status == "digunakan" && id == null) {
                        Text("Truk ini sedang dipakai pengiriman lain.", color = PwbRed, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 10.dp))
                    }
                }

                Spacer(Modifier.height16())
                JudulBagian("Surat jalan")
                Kartu {
                    Isian(penjual, { penjual = it }, "Penjual", petunjuk = "Contoh: PT Semen Conch")
                    Saran(
                        o.penjual.filter { it.contains(penjual.trim(), ignoreCase = true) && !it.equals(penjual.trim(), ignoreCase = true) }
                            .take(if (penjual.isBlank()) 3 else 4),
                        { it }
                    ) { penjual = it }
                    barang.forEachIndexed { i, b ->
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(12.dp))
                                .border(1.dp, PwbLine, RoundedCornerShape(12.dp)).padding(start = 12.dp, end = 12.dp, top = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Barang ${i + 1}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PwbNavy, modifier = Modifier.weight(1f))
                                IconButton(onClick = { if (barang.size > 1) barang.removeAt(i) else barang[0] = Barang() }) {
                                    Icon(Icons.Filled.Close, "Hapus barang", tint = PwbRed)
                                }
                            }
                            Isian(b.nama, { barang[i] = barang[i].copy(nama = it) }, "Nama barang", petunjuk = "Ketik / pilih dari Data Barang")
                            // Saran dari Data Barang: ketuk untuk mengisi nama, kode & satuan sekaligus
                            Saran(
                                o.katalog.filter {
                                    (b.nama.isBlank() || it.nama.contains(b.nama.trim(), ignoreCase = true) || it.kode.contains(b.nama.trim(), ignoreCase = true)) &&
                                        !it.nama.equals(b.nama.trim(), ignoreCase = true)
                                }.take(if (b.nama.isBlank()) 3 else 5),
                                { listOf(it.nama, it.kode, it.satuan).filter { t -> t.isNotBlank() }.joinToString(" · ") }
                            ) { k -> barang[i] = barang[i].copy(nama = k.nama, kode = k.kode.ifBlank { barang[i].kode }, satuan = k.satuan.ifBlank { barang[i].satuan }) }
                            Isian(b.kode, { barang[i] = barang[i].copy(kode = it) }, "Kode barang", petunjuk = "SMN-50")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Isian(b.qty, { barang[i] = barang[i].copy(qty = it) }, "Qty", Modifier.weight(1f), petunjuk = "500", keyboard = KeyboardType.Decimal)
                                Isian(b.satuan, { barang[i] = barang[i].copy(satuan = it) }, "Satuan", Modifier.weight(1f), petunjuk = "sak / ton / pcs")
                            }
                        }
                    }
                    TombolAksi("Tambah barang", Icons.Filled.Add, { barang.add(Barang()) }, Modifier.fillMaxWidth())
                }

                Spacer(Modifier.height16())
                JudulBagian("Rute")
                Kartu {
                    PilihanRute(Icons.Filled.Factory, "Lewat pabrik", "Menuju pabrik → muat → kirim ke tujuan", lewatPabrik) { lewatPabrik = true }
                    Spacer(Modifier.height10())
                    PilihanRute(Icons.Filled.LocationCity, "Dalam kota", "Langsung ke tujuan tanpa ke pabrik", !lewatPabrik) { lewatPabrik = false }
                    Spacer(Modifier.height16())
                    Isian(asal, { asal = it }, "Asal (opsional)", petunjuk = "Kosongkan: otomatis dari posisi truk")
                    Isian(tujuan, { tujuan = it }, "Tujuan (opsional)", petunjuk = "Kosongkan: otomatis dari alamat pelanggan")
                }

                Spacer(Modifier.height16())
                JudulBagian("Jadwal")
                Kartu {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KotakTanggal("Tanggal kirim", tanggalKirim, { tanggalKirim = it }, Modifier.weight(1f))
                        KotakTanggal("Estimasi tiba", estimasi, { estimasi = it }, Modifier.weight(1f))
                    }
                    Isian(noResi, { noResi = it }, "Nomor resi", petunjuk = if (id == null) "Otomatis: ${o.resiBaru}" else "")
                    if (id != null) {
                        Pilihan("Status", status, o.status, { it.label }, { status = it })
                        Text(
                            "Status biasanya berubah otomatis dari lokasi HP supir. Ubah manual hanya kalau perlu.",
                            fontSize = 12.sp, color = PwbTextSecondary
                        )
                    }
                }

                if (galat != null) {
                    Spacer(Modifier.height16())
                    Text(galat ?: "", color = PwbRed, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height16())
                TombolUtama(if (id == null) "Buat pengiriman" else "Simpan perubahan", { simpan() }, ikon = Icons.Filled.Save, memuat = menyimpan)
                Spacer(Modifier.height16())
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun PilihanRute(ikon: ImageVector, judul: String, ket: String, aktif: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (aktif) PwbSky else Color.White)
            .border(if (aktif) 2.dp else 1.dp, if (aktif) PwbNavy else PwbLine, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(ikon, null, tint = PwbNavy, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(judul, fontWeight = FontWeight.Bold, color = PwbText)
            Text(ket, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
        RadioButton(selected = aktif, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = PwbNavy))
    }
}

/** Kotak tanggal → kalender Android. Nilai disimpan "yyyy-MM-dd". */
@Composable
private fun KotakTanggal(label: String, nilai: String, onUbah: (String) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    Column(modifier.padding(bottom = 14.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PwbText, modifier = Modifier.padding(bottom = 6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, PwbLine, RoundedCornerShape(12.dp))
                .clickable {
                    val c = Calendar.getInstance()
                    runCatching { ISO.parse(nilai) }.getOrNull()?.let { c.time = it }
                    DatePickerDialog(context, { _, y, mo, d ->
                        onUbah(String.format(Locale.US, "%04d-%02d-%02d", y, mo + 1, d))
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.CalendarMonth, null, tint = PwbNavy, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(tampilTanggal(nilai), color = PwbText, fontSize = 14.sp)
        }
    }
}

private val ISO = SimpleDateFormat("yyyy-MM-dd", Locale.US)

private fun hariIni(tambahHari: Int): String {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_MONTH, tambahHari)
    return ISO.format(c.time)
}

private fun tampilTanggal(iso: String): String =
    runCatching { SimpleDateFormat("d MMM yyyy", Locale("id")).format(ISO.parse(iso)!!) }.getOrDefault("Pilih tanggal")

private fun Modifier.height16() = this.then(Modifier.padding(top = 16.dp))
private fun Modifier.height10() = this.then(Modifier.padding(top = 10.dp))


/** Deretan pilihan cepat di bawah isian (ketuk untuk memakai). */
@Composable
private fun <T> Saran(daftar: List<T>, teks: (T) -> String, onPilih: (T) -> Unit) {
    if (daftar.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        daftar.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PwbBg)
                    .clickable { onPilih(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.Add, null, tint = PwbNavy, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(teks(item), fontSize = 13.sp, color = PwbNavy)
            }
        }
    }
}
