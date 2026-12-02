package com.pwb.admin.ui.armada

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.Armada
import com.pwb.admin.data.ArmadaTruk
import com.pwb.admin.data.KejadianRealtime
import com.pwb.admin.data.Realtime
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pwb.admin.ui.komponen.Aksi
import com.pwb.admin.ui.komponen.ChipPilih
import com.pwb.admin.ui.komponen.ChipStatus
import com.pwb.admin.ui.komponen.IsiMuat
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.Kosong
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.TombolAksi
import com.pwb.admin.ui.komponen.rememberMuat
import com.pwb.admin.ui.peta.PetaArmada
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbGreen
import com.pwb.admin.ui.theme.PwbHint
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import kotlinx.coroutines.delay

private enum class Saring(val label: String) { Semua("Semua"), Jalan("Ada pesanan"), Tersedia("Tanpa pesanan"), Lama("Lokasi lama") }

@Composable
fun ArmadaScreen() {
    val m = rememberMuat { AdminApi.armada(it) }
    var terpilih by remember { mutableStateOf<Int?>(null) }
    var saring by remember { mutableStateOf(Saring.Semua) }
    var modeDaftar by remember { mutableStateOf(false) }
    var refit by remember { mutableStateOf(0) }

    // REALTIME: posisi truk didorong server begitu HP supir mengirim lokasi.
    // Data lengkap (status pesanan, dll.) tiap 30 detik; tanpa realtime tiap 5 detik seperti dulu.
    var tersambung by remember { mutableStateOf(false) }
    var terakhirMuat by remember { mutableStateOf(0L) }
    LaunchedEffect(m.versi) { terakhirMuat = System.currentTimeMillis() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            if (System.currentTimeMillis() - terakhirMuat >= (if (tersambung) 30_000L else 5_000L) - 200) m.ulang()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        // Hanya selama layar terlihat; aplikasi ke latar belakang → sambungan ditutup
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                Realtime.ikuti { m.data?.realtime }.collect { k ->
                    when (k) {
                        KejadianRealtime.Tersambung -> tersambung = true
                        KejadianRealtime.Terputus -> tersambung = false
                        KejadianRealtime.Segarkan -> m.ulang()
                        is KejadianRealtime.Lokasi -> {
                            val a = m.data
                            val baru = a?.denganLokasi(k.id, k.lat, k.lng, k.waktuMs)
                            if (baru == null) m.ulang() else if (baru !== a) m.data = baru
                        }
                    }
                }
            } finally {
                tersambung = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(PwbBg)) {
        val a = m.data
        KepalaLayar(
            judul = "Peta Armada",
            subjudul = a?.let { "${it.truk.size} truk · " + (if (tersambung) "● realtime" else "diperbarui ${it.diperbarui}") } ?: "Memuat…",
        ) {
            IconButton(onClick = { m.ulang() }) { Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White) }
            IconButton(onClick = { modeDaftar = !modeDaftar }) {
                Icon(if (modeDaftar) Icons.Filled.Map else Icons.Filled.List, if (modeDaftar) "Peta" else "Daftar", tint = Color.White)
            }
        }

        IsiMuat(m) { armada ->
            val tampil = armada.truk.filter {
                when (saring) {
                    Saring.Semua -> true
                    Saring.Jalan -> it.pesanan != null
                    Saring.Tersedia -> it.pesanan == null
                    Saring.Lama -> it.lama
                }
            }
            val tampilArmada = Armada(armada.pabrik, tampil, armada.diperbarui, armada.realtime)

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Saring.values().forEach { s ->
                    val jumlah = armada.truk.count {
                        when (s) {
                            Saring.Semua -> true
                            Saring.Jalan -> it.pesanan != null
                            Saring.Tersedia -> it.pesanan == null
                            Saring.Lama -> it.lama
                        }
                    }
                    ChipPilih(s.label, saring == s, { saring = s; terpilih = null }, jumlah)
                }
            }

            if (modeDaftar) {
                DaftarTruk(tampil) { t -> terpilih = t.id; modeDaftar = false }
            } else {
                val pilihan = tampil.firstOrNull { it.id == terpilih }
                Box(Modifier.fillMaxSize()) {
                    PetaArmada(
                        armada = tampilArmada,
                        terpilihId = terpilih,
                        onPilih = { terpilih = it },
                        modifier = Modifier.fillMaxSize(),
                        refitKey = refit,
                        fokus = pilihan,
                    )
                    Legenda(Modifier.align(Alignment.TopStart).padding(12.dp))
                    SmallFloatingActionButton(
                        onClick = { terpilih = null; refit++ },
                        containerColor = Color.White,
                        contentColor = PwbNavy,
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    ) { Icon(Icons.Filled.CenterFocusStrong, "Tampilkan semua") }

                    if (pilihan != null) {
                        KartuTruk(pilihan, onTutup = { terpilih = null }, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
                    } else if (tampil.none { it.adaLokasi }) {
                        Kartu(Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
                            Text("Belum ada truk yang mengirim lokasi.", color = PwbTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legenda(modifier: Modifier) {
    Column(
        modifier.shadow(2.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Titik(Color(0xFF06316B), "Ada pesanan")
        Titik(Color(0xFF16A34A), "Tanpa pesanan")
        Titik(Color(0xFF94A3B8), "Lokasi > 30 menit")
    }
}

@Composable
private fun Titik(warna: Color, teks: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(warna))
        Spacer(Modifier.width(6.dp))
        Text(teks, fontSize = 11.sp, color = PwbText)
    }
}

/** Kartu info truk yang diketuk di peta. */
@Composable
private fun KartuTruk(t: ArmadaTruk, onTutup: () -> Unit, modifier: Modifier) {
    val sesi = LocalSesi.current
    val context = LocalContext.current
    Kartu(modifier.shadow(8.dp, RoundedCornerShape(16.dp))) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.plat, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = PwbNavy)
                    Spacer(Modifier.width(8.dp))
                    Text("${t.jenis} · ${t.kapasitas}", fontSize = 12.5.sp, color = PwbTextSecondary)
                }
                Text(t.supir, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PwbText)
                Text(
                    (t.waktuRelatif?.let { "Lokasi $it" } ?: "Belum ada lokasi") + (t.zona?.let { " · $it" } ?: ""),
                    fontSize = 12.5.sp, color = if (t.lama) PwbRed else PwbGreen, fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = onTutup) { Icon(Icons.Filled.Close, "Tutup", tint = PwbHint) }
        }

        val p = t.pesanan
        if (p != null) {
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF1F5FB))
                    .clickable(enabled = p.id != null) { p.id?.let { sesi.buka(Layar.Detail(it)) } }
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Inventory2, null, tint = PwbNavy, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(p.noResi, fontWeight = FontWeight.Bold, color = PwbNavy, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    ChipStatus(p.status, p.warna)
                }
                Spacer(Modifier.height(4.dp))
                Text(p.pelanggan ?: "-", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = PwbText)
                Text("${p.rute} · ${p.muatan}", fontSize = 12.5.sp, color = PwbTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TombolAksi("Telepon", Icons.Filled.Call, { Aksi.telepon(context, t.telepon) }, Modifier.weight(1f))
            TombolAksi("WhatsApp", Icons.Filled.Chat, { Aksi.whatsapp(context, t.telepon, "Halo ${t.supir}, ") }, Modifier.weight(1f), warna = PwbGreen)
            val lat = t.lat
            val lng = t.lng
            if (lat != null && lng != null) {
                TombolAksi("Maps", Icons.Filled.Directions, { Aksi.peta(context, lat, lng, t.plat) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DaftarTruk(daftar: List<ArmadaTruk>, onPilih: (ArmadaTruk) -> Unit) {
    if (daftar.isEmpty()) {
        Kosong("Tidak ada truk di filter ini", Icons.Filled.LocalShipping)
        return
    }
    val urut = daftar.sortedWith(compareBy<ArmadaTruk> { it.pesanan == null }.thenBy { it.lama }.thenBy { it.plat })
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(urut, key = { it.id }) { t ->
            Kartu(onClick = { onPilih(t) }, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(
                            when {
                                t.lama -> Color(0xFFE2E8F0)
                                t.pesanan != null -> Color(0xFFDBEAFE)
                                else -> Color(0xFFDCFCE7)
                            }
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.LocalShipping, null, modifier = Modifier.size(22.dp),
                            tint = when { t.lama -> Color(0xFF64748B); t.pesanan != null -> PwbNavy; else -> PwbGreen }
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.plat, fontWeight = FontWeight.ExtraBold, color = PwbNavy, fontSize = 15.sp)
                        Text(t.supir, fontSize = 13.5.sp, color = PwbText)
                        Text(
                            t.pesanan?.let { "${it.noResi} · ${it.pelanggan ?: "-"}" } ?: "Tanpa pesanan",
                            fontSize = 12.5.sp, color = PwbTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        t.pesanan?.let { ChipStatus(it.status, it.warna) }
                        Spacer(Modifier.height(4.dp))
                        Text(t.waktuRelatif ?: "tanpa lokasi", fontSize = 11.sp, color = if (t.lama) PwbRed else PwbHint)
                    }
                }
            }
        }
    }
}
