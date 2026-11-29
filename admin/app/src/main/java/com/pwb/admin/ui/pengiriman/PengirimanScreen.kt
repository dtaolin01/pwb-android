package com.pwb.admin.ui.pengiriman

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.PengirimanRingkas
import com.pwb.admin.ui.beranda.BarisPengiriman
import com.pwb.admin.ui.komponen.ChipPilih
import com.pwb.admin.ui.komponen.Gagal
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.Kosong
import com.pwb.admin.ui.komponen.KotakCari
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.Memuat
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Kode filter → label chip. "aktif" = semua status yang belum selesai. */
private val FILTER = listOf(
    "aktif" to "Aktif",
    "" to "Semua",
    "menunggu" to "Menunggu",
    "menuju_pabrik" to "Menuju Pabrik",
    "muat" to "Muat",
    "dalam_perjalanan" to "Dalam Pengiriman",
    "tiba" to "Tiba",
    "terkirim" to "Terkirim",
    "tertunda" to "Tertunda",
)

@Composable
fun PengirimanScreen() {
    val sesi = LocalSesi.current
    val scope = rememberCoroutineScope()

    var cari by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("aktif") }
    val daftar = remember { mutableStateListOf<PengirimanRingkas>() }
    var halaman by remember { mutableStateOf(1) }
    var halamanAkhir by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(0) }
    var memuat by remember { mutableStateOf(false) }
    var gagal by remember { mutableStateOf<String?>(null) }
    var versi by remember { mutableStateOf(0) }

    suspend fun muat(hal: Int) {
        memuat = true
        try {
            val h = AdminApi.daftarPengiriman(sesi.token, cari.trim(), status, hal)
            if (hal == 1) daftar.clear()
            daftar.addAll(h.data)
            halaman = h.halaman
            halamanAkhir = h.halamanAkhir
            total = h.total
            gagal = null
        } catch (e: AdminApi.ApiException) {
            if (e.isUnauthorized) sesi.keluar(e.message) else gagal = e.message
        } finally {
            memuat = false
        }
    }

    // Muat ulang saat filter / pencarian berubah (pencarian ditunda sebentar sambil mengetik)
    LaunchedEffect(status, cari, versi, sesi.versiData) {
        if (cari.isNotEmpty()) delay(400)
        muat(1)
    }

    Box(Modifier.fillMaxSize().background(PwbBg)) {
        Column(Modifier.fillMaxSize()) {
            KepalaLayar("Pengiriman", if (memuat && daftar.isEmpty()) "Memuat…" else "$total pengiriman") {
                IconButton(onClick = { versi++ }) { Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White) }
            }
            KotakCari(cari, { cari = it }, "Cari resi, pelanggan, plat, tujuan…", Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FILTER.forEach { (kode, label) -> ChipPilih(label, status == kode, { status = kode }) }
            }

            when {
                daftar.isEmpty() && memuat -> Memuat()
                daftar.isEmpty() && gagal != null -> Gagal(gagal ?: "", { versi++ })
                daftar.isEmpty() -> Kosong(if (cari.isBlank()) "Belum ada pengiriman di sini" else "Tidak ditemukan", Icons.Filled.Inventory2)
                else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
                    item {
                        Kartu(padding = 0.dp) {
                            daftar.forEachIndexed { i, p ->
                                BarisPengiriman(p) { sesi.buka(Layar.Detail(p.id)) }
                                if (i < daftar.lastIndex) com.pwb.admin.ui.komponen.Pemisah(Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                    item {
                        if (halaman < halamanAkhir) {
                            Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                                if (memuat) CircularProgressIndicator(color = PwbNavy)
                                else OutlinedButton(onClick = { scope.launch { muat(halaman + 1) } }, shape = RoundedCornerShape(12.dp)) {
                                    Text("Muat lebih banyak", color = PwbNavy, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else if (daftar.size > 5) {
                            Text("Semua sudah ditampilkan", color = PwbTextSecondary, fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { sesi.buka(Layar.FormPengiriman()) },
            containerColor = PwbNavy,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Filled.Add, null)
            Text("  Pengiriman baru", fontWeight = FontWeight.Bold)
        }
    }
}
