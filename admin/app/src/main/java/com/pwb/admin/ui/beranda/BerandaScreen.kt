package com.pwb.admin.ui.beranda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.Peringatan
import com.pwb.admin.data.PengirimanRingkas
import com.pwb.admin.data.Ringkasan
import com.pwb.admin.ui.komponen.Aksi
import com.pwb.admin.ui.komponen.ChipStatus
import com.pwb.admin.ui.komponen.IkonBulat
import com.pwb.admin.ui.komponen.IsiMuat
import com.pwb.admin.ui.komponen.JudulBagian
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.Pemisah
import com.pwb.admin.ui.komponen.TombolAksi
import com.pwb.admin.ui.komponen.rememberMuat
import com.pwb.admin.ui.theme.PwbAmber
import com.pwb.admin.ui.theme.PwbAmberBg
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbBlueBg
import com.pwb.admin.ui.theme.PwbBlueText
import com.pwb.admin.ui.theme.PwbGreen
import com.pwb.admin.ui.theme.PwbGreenBg
import com.pwb.admin.ui.theme.PwbHint
import com.pwb.admin.ui.theme.PwbLine
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbNavyDark
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbRedBg
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import com.pwb.admin.ui.theme.warnaStatus
import com.pwb.admin.ui.utama.Tab
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BerandaScreen(onKeTab: (Tab) -> Unit) {
    val sesi = LocalSesi.current
    val m = rememberMuat(sesi.versiData) { AdminApi.ringkasan(it) }

    // Segarkan otomatis tiap 60 detik
    LaunchedEffect(Unit) { while (true) { delay(60_000); m.ulang() } }

    LazyColumn(Modifier.fillMaxSize().background(PwbBg), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Kepala(sesi.admin.nama, m.data?.diperbarui, memuat = m.memuat, onSegarkan = { m.ulang() }) }
        item {
            Box(Modifier.offset(y = (-46).dp).padding(horizontal = 16.dp)) {
                IsiMuat(m) { r -> AngkaUtama(r, onKeTab) }
            }
        }
        val r = m.data
        if (r != null) {
            item { Column(Modifier.offset(y = (-34).dp)) { IsiBeranda(r, onKeTab) } }
        }
    }
}

@Composable
private fun Kepala(nama: String, diperbarui: String?, memuat: Boolean, onSegarkan: () -> Unit) {
    val jam = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val salam = when (jam) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }
    val tanggal = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id")).format(Date())
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(PwbNavyDark, PwbNavy)))
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 64.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("$salam,", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                Text(nama, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    tanggal + (diperbarui?.let { " · diperbarui $it" } ?: ""),
                    color = Color.White.copy(alpha = 0.7f), fontSize = 12.5.sp
                )
            }
            IconButton(onClick = onSegarkan, enabled = !memuat) {
                Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White)
            }
        }
    }
}

/* ======================= Angka utama (2 x 2) ======================= */

@Composable
private fun AngkaUtama(r: Ringkasan, onKeTab: (Tab) -> Unit) {
    val a = r.angka
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KartuAngka("Pengiriman aktif", a.pengirimanAktif.toString(), Icons.Filled.Inventory2, PwbBlueText, PwbBlueBg, Modifier.weight(1f)) { onKeTab(Tab.Pengiriman) }
            KartuAngka("Selesai hari ini", a.selesaiHariIni.toString(), Icons.Filled.CheckCircle, PwbGreen, PwbGreenBg, Modifier.weight(1f),
                keterangan = "${a.selesaiBulanIni} bulan ini") { onKeTab(Tab.Pengiriman) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KartuAngka("Truk di jalan", "${a.trukJalan}/${a.trukTotal}", Icons.Filled.LocalShipping, PwbAmber, PwbAmberBg, Modifier.weight(1f),
                keterangan = "${a.trukTersedia} tersedia") { onKeTab(Tab.Armada) }
            KartuAngka("Pelanggan", a.pelanggan.toString(), Icons.Filled.Business, PwbNavy, Color(0xFFE0E7FF), Modifier.weight(1f)) { onKeTab(Tab.Data) }
        }
    }
}

@Composable
private fun KartuAngka(
    label: String,
    nilai: String,
    ikon: ImageVector,
    warna: Color,
    latar: Color,
    modifier: Modifier,
    keterangan: String? = null,
    onClick: () -> Unit,
) {
    Kartu(modifier, onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IkonBulat(ikon, warna, latar, 38.dp)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, null, tint = PwbHint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(nilai, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = PwbText)
        Text(label, fontSize = 13.sp, color = PwbTextSecondary, fontWeight = FontWeight.SemiBold)
        if (keterangan != null) Text(keterangan, fontSize = 11.5.sp, color = PwbHint)
    }
}

/* ======================= Isi bawah ======================= */

@Composable
private fun IsiBeranda(r: Ringkasan, onKeTab: (Tab) -> Unit) {
    val sesi = LocalSesi.current
    Column(Modifier.padding(horizontal = 16.dp)) {

        // Aksi cepat
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AksiCepat("Buat\npengiriman", Icons.Filled.AddBox, Modifier.weight(1f)) { sesi.buka(Layar.FormPengiriman()) }
            AksiCepat("Peta\narmada", Icons.Filled.Map, Modifier.weight(1f)) { onKeTab(Tab.Armada) }
            AksiCepat("Pesan\nmasuk", Icons.Filled.Mail, Modifier.weight(1f), lencana = r.angka.pesanBaru) { sesi.buka(Layar.PesanMasuk) }
            if (r.admin.pemilik) {
                AksiCepat("Akun\nbaru", Icons.Filled.PersonAdd, Modifier.weight(1f), lencana = r.angka.akunMenunggu) { sesi.buka(Layar.AkunAdmin) }
            }
        }

        // Perlu perhatian
        Spacer(Modifier.height(20.dp))
        JudulBagian("Perlu perhatian")
        if (r.peringatan.isEmpty()) {
            Kartu {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IkonBulat(Icons.Filled.ThumbUp, PwbGreen, PwbGreenBg, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Semua aman", fontWeight = FontWeight.Bold, color = PwbText)
                        Text("Semua truk aktif mengirim lokasi dan tidak ada yang terlambat.", fontSize = 13.sp, color = PwbTextSecondary)
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                r.peringatan.forEach { KartuPeringatan(it) }
            }
        }

        // Status pengiriman aktif
        Spacer(Modifier.height(20.dp))
        JudulBagian("Status pengiriman aktif")
        Kartu {
            val total = r.perStatus.sumOf { it.jumlah }.coerceAtLeast(1)
            r.perStatus.forEachIndexed { i, s ->
                val (teks, latar) = warnaStatus(s.warna)
                Column(Modifier.fillMaxWidth().clickable { onKeTab(Tab.Pengiriman) }.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.label, fontSize = 14.sp, color = PwbText, modifier = Modifier.weight(1f))
                        Text(s.jumlah.toString(), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = if (s.jumlah > 0) teks else PwbHint)
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(latar)) {
                        Box(Modifier.fillMaxWidth(s.jumlah / total.toFloat()).height(6.dp).clip(RoundedCornerShape(50)).background(teks))
                    }
                }
                if (i < r.perStatus.lastIndex) Pemisah()
            }
        }

        // Terbaru
        Spacer(Modifier.height(20.dp))
        JudulBagian("Aktivitas terbaru") {
            Text("Lihat semua", color = PwbNavy, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onKeTab(Tab.Pengiriman) }.padding(4.dp))
        }
        Kartu(padding = 0.dp) {
            r.terbaru.forEachIndexed { i, p ->
                BarisPengiriman(p) { sesi.buka(Layar.Detail(p.id)) }
                if (i < r.terbaru.lastIndex) Pemisah(Modifier.padding(horizontal = 16.dp))
            }
            if (r.terbaru.isEmpty()) Text("Belum ada pengiriman.", color = PwbTextSecondary, modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun AksiCepat(teks: String, ikon: ImageVector, modifier: Modifier, lencana: Int = 0, onClick: () -> Unit) {
    Kartu(modifier, onClick = onClick, padding = 12.dp) {
        Box {
            IkonBulat(ikon, PwbNavy, Color(0xFFE6EEFB), 40.dp)
            if (lencana > 0) {
                Text(
                    lencana.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)
                        .clip(RoundedCornerShape(50)).background(PwbRed).padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(teks, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, color = PwbText)
    }
}

@Composable
private fun KartuPeringatan(w: Peringatan) {
    val sesi = LocalSesi.current
    val context = LocalContext.current
    val gps = w.jenis == "gps"
    Kartu {
        Row(verticalAlignment = Alignment.Top) {
            IkonBulat(if (gps) Icons.Filled.GpsOff else Icons.Filled.Schedule, if (gps) PwbRed else PwbAmber, if (gps) PwbRedBg else PwbAmberBg, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(w.judul, fontWeight = FontWeight.Bold, color = PwbText, fontSize = 14.5.sp)
                Text(w.isi, fontSize = 13.sp, color = PwbTextSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (w.telepon != null) {
                TombolAksi("Telepon supir", Icons.Filled.Call, { Aksi.telepon(context, w.telepon) }, Modifier.weight(1f))
            }
            if (w.pengirimanId != null) {
                TombolAksi("Lihat", Icons.Filled.ChevronRight, { sesi.buka(Layar.Detail(w.pengirimanId)) }, Modifier.weight(1f))
            }
        }
    }
}

/** Satu baris pengiriman (dipakai juga di layar lain). */
@Composable
fun BarisPengiriman(p: PengirimanRingkas, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.noResi, fontWeight = FontWeight.ExtraBold, color = PwbNavy, fontSize = 14.sp)
                if (p.plat != null) {
                    Text(" · ${p.plat}", color = PwbTextSecondary, fontSize = 12.5.sp)
                }
            }
            Text(p.pelanggan, color = PwbText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${p.asal} → ${p.tujuan}", color = PwbTextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            ChipStatus(p.statusLabel, p.warna)
            if (p.diperbarui != null) {
                Spacer(Modifier.height(4.dp))
                Text(p.diperbarui, fontSize = 11.sp, color = PwbHint)
            }
        }
    }
}

@Suppress("unused")
private val GarisTipis = PwbLine
