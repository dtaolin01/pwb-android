package com.pwb.admin.ui.master

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.ui.komponen.Aksi
import com.pwb.admin.ui.komponen.ChipPilih
import com.pwb.admin.ui.komponen.ChipStatus
import com.pwb.admin.ui.komponen.IkonBulat
import com.pwb.admin.ui.komponen.Inisial
import com.pwb.admin.ui.komponen.IsiMuat
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.Kosong
import com.pwb.admin.ui.komponen.KotakCari
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.rememberMuat
import com.pwb.admin.ui.theme.PwbAmber
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbBlueBg
import com.pwb.admin.ui.theme.PwbHint
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary

private enum class Jenis(val label: String, val ikon: ImageVector) {
    Truk("Truk", Icons.Filled.LocalShipping),
    Supir("Supir", Icons.Filled.Person),
    Pelanggan("Pelanggan", Icons.Filled.Business),
    Checker("Checker", Icons.Filled.Badge),
}

@Composable
fun MasterScreen() {
    val sesi = LocalSesi.current
    var jenis by remember { mutableStateOf(Jenis.Truk) }
    var cari by remember { mutableStateOf("") }
    var versi by remember { mutableStateOf(0) }

    Box(Modifier.fillMaxSize().background(PwbBg)) {
        Column(Modifier.fillMaxSize()) {
            KepalaLayar("Data", "Truk, supir, pelanggan & checker") {
                IconButton(onClick = { versi++ }) { Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White) }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Jenis.values().forEach { j -> ChipPilih(j.label, jenis == j, { jenis = j; cari = "" }) }
            }
            KotakCari(cari, { cari = it }, "Cari ${jenis.label.lowercase()}…", Modifier.padding(16.dp))

            when (jenis) {
                Jenis.Truk -> DaftarTruk(cari, versi)
                Jenis.Supir -> DaftarSupir(cari, versi)
                Jenis.Pelanggan -> DaftarPelanggan(cari, versi)
                Jenis.Checker -> DaftarChecker(cari, versi)
            }
        }

        FloatingActionButton(
            onClick = {
                sesi.buka(
                    when (jenis) {
                        Jenis.Truk -> Layar.FormTruk()
                        Jenis.Supir -> Layar.FormSupir()
                        Jenis.Pelanggan -> Layar.FormPelanggan()
                        Jenis.Checker -> Layar.FormChecker()
                    }
                )
            },
            containerColor = PwbNavy,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(Icons.Filled.Add, "Tambah ${jenis.label}") }
    }
}

private val PADDING_DAFTAR = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)

@Composable
private fun DaftarTruk(cari: String, versi: Int) {
    val sesi = LocalSesi.current
    val m = rememberMuat(versi, sesi.versiData) { AdminApi.daftarTruk(it) }
    IsiMuat(m) { d ->
        val tampil = d.data.filter { cari.isBlank() || it.plat.contains(cari, true) || (it.supir ?: "").contains(cari, true) || it.jenis.contains(cari, true) }
        if (tampil.isEmpty()) Kosong("Belum ada truk", Icons.Filled.LocalShipping)
        else LazyColumn(contentPadding = PADDING_DAFTAR, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tampil, key = { it.id }) { t ->
                Kartu(onClick = { sesi.buka(Layar.FormTruk(t)) }, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IkonBulat(Icons.Filled.LocalShipping, PwbNavy, PwbBlueBg, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.plat, fontWeight = FontWeight.ExtraBold, color = PwbNavy, fontSize = 15.sp)
                            Text("${t.jenis} · ${t.kapasitasTon} ton", fontSize = 13.sp, color = PwbTextSecondary)
                            Text(t.supir ?: "Belum ada supir", fontSize = 13.5.sp, color = if (t.supir == null) PwbAmber else PwbText)
                        }
                        ChipStatus(t.statusLabel, when (t.status) { "tersedia" -> "green"; "digunakan" -> "blue"; else -> "amber" })
                    }
                }
            }
        }
    }
}

@Composable
private fun DaftarSupir(cari: String, versi: Int) {
    val sesi = LocalSesi.current
    val context = LocalContext.current
    val m = rememberMuat(versi, sesi.versiData) { AdminApi.daftarSupir(it) }
    IsiMuat(m) { d ->
        val tampil = d.filter { cari.isBlank() || it.nama.contains(cari, true) || (it.telepon ?: "").contains(cari) }
        if (tampil.isEmpty()) Kosong("Belum ada supir", Icons.Filled.Person)
        else LazyColumn(contentPadding = PADDING_DAFTAR, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tampil, key = { it.id }) { s ->
                Kartu(onClick = { sesi.buka(Layar.FormSupir(s)) }, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Inisial(s.nama, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.nama, fontWeight = FontWeight.Bold, color = PwbText, fontSize = 15.sp)
                            Text(s.telepon ?: "Tanpa nomor", fontSize = 13.sp, color = PwbTextSecondary)
                            Text(s.truk?.let { "Truk $it" } ?: "Belum memegang truk", fontSize = 12.5.sp, color = if (s.truk == null) PwbAmber else PwbNavy)
                        }
                        if (s.telepon != null) {
                            IconButton(onClick = { Aksi.telepon(context, s.telepon) }) { Icon(Icons.Filled.Call, "Telepon", tint = PwbNavy) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaftarPelanggan(cari: String, versi: Int) {
    val sesi = LocalSesi.current
    val m = rememberMuat(versi, sesi.versiData) { AdminApi.daftarPelanggan(it) }
    IsiMuat(m) { d ->
        val tampil = d.filter { cari.isBlank() || it.nama.contains(cari, true) || (it.kota ?: "").contains(cari, true) || it.kontak.contains(cari, true) }
        if (tampil.isEmpty()) Kosong("Belum ada pelanggan", Icons.Filled.Business)
        else LazyColumn(contentPadding = PADDING_DAFTAR, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tampil, key = { it.id }) { c ->
                Kartu(onClick = { sesi.buka(Layar.FormPelanggan(c)) }, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Inisial(c.nama, 44.dp, latar = Color(0xFFE0E7FF))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.nama, fontWeight = FontWeight.Bold, color = PwbText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${c.kontak}${c.kota?.let { " · $it" } ?: ""}", fontSize = 13.sp, color = PwbTextSecondary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${c.jumlahPengiriman} pengiriman", fontSize = 12.5.sp, color = PwbNavy)
                                if (!c.adaLokasi) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Filled.LocationOff, null, tint = PwbAmber, modifier = Modifier.size(14.dp))
                                    Text(" lokasi belum ada", fontSize = 12.sp, color = PwbAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaftarChecker(cari: String, versi: Int) {
    val sesi = LocalSesi.current
    val m = rememberMuat(versi, sesi.versiData) { AdminApi.daftarChecker(it) }
    IsiMuat(m) { d ->
        val tampil = d.filter { cari.isBlank() || it.nama.contains(cari, true) || it.telepon.contains(cari) }
        if (tampil.isEmpty()) Kosong("Belum ada akun checker", Icons.Filled.Badge)
        else LazyColumn(contentPadding = PADDING_DAFTAR, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tampil, key = { it.id }) { c ->
                Kartu(onClick = { sesi.buka(Layar.FormChecker(c)) }, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Inisial(c.nama, 44.dp, latar = Color(0xFFFEF3C7), warna = PwbAmber)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.nama, fontWeight = FontWeight.Bold, color = PwbText, fontSize = 15.sp)
                            Text(c.telepon, fontSize = 13.sp, color = PwbTextSecondary)
                        }
                        ChipStatus(if (c.aktif) "Aktif" else "Nonaktif", if (c.aktif) "green" else "red")
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private val Abu = PwbHint
