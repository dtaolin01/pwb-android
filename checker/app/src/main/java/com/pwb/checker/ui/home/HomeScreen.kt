package com.pwb.checker.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.checker.R
import com.pwb.checker.data.CheckerApi
import com.pwb.checker.ui.theme.*

private val Amber = Color(0xFFB45309)
private val AmberBg = Color(0xFFFEF3C7)
private val GreenText = Color(0xFF15803D)

/**
 * Halaman utama checker:
 * - Beranda    : peta pabrik + daftar truk di area pabrik & yang sedang mendekati
 * - Notifikasi : riwayat truk mendekati / tiba / keluar
 */
@Composable
fun HomeScreen(
    namaChecker: String?,
    daftar: CheckerApi.DaftarTruk?,
    notifikasi: List<CheckerApi.Notifikasi>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpenNotifikasi: () -> Unit,
    onLogout: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var confirmLogout by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PwbNavy,
        bottomBar = {
            BottomBar(tab) {
                tab = it
                if (it == 1) onOpenNotifikasi()
            }
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = inner.calculateBottomPadding())
                .background(PwbNavy)
        ) {
            // ===== Header biru (sama dengan aplikasi supir) =====
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_pwb_white),   // TODO: logo PWB putih
                    contentDescription = "Logo PWB",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.width(64.dp).height(40.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("PUTRA WIJAYA BERJAYA", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
                    Text("Checker Pabrik", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                }
                IconButton(onClick = { confirmLogout = true }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }

            // ===== Konten putih =====
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Color(0xFFF7F9FD))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                if (error != null) {
                    Text(
                        error,
                        color = PwbRed,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PwbRed.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (tab == 0) {
                    when {
                        daftar != null -> Beranda(namaChecker, daftar, onRefresh)
                        isLoading -> Loading()
                        else -> Kosong(Icons.Filled.CloudOff, "Data belum dimuat", "Periksa koneksi internet lalu muat ulang.", onRefresh)
                    }
                } else {
                    DaftarNotifikasi(notifikasi, isLoading, onRefresh)
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Keluar dari aplikasi?") },
            text = { Text("Notifikasi truk tidak akan muncul lagi sampai Anda login kembali.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onLogout() }) {
                    Text("Keluar", color = PwbRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Batal") } }
        )
    }
}

/* ======================= Beranda ======================= */

@Composable
private fun Beranda(namaChecker: String?, d: CheckerApi.DaftarTruk, onRefresh: () -> Unit) {
    Text(
        if (namaChecker != null) "Halo, $namaChecker" else "Pantauan Pabrik",
        color = PwbTextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp)
    )
    Text(
        d.pabrik.nama,
        color = PwbNavy, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
    )

    if (!d.pabrik.diatur) {
        Spacer(Modifier.height(12.dp))
        Text(
            "Lokasi pabrik belum diatur. Minta admin mengisi menu Lokasi Pabrik di dashboard website.",
            color = Amber, fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(AmberBg, RoundedCornerShape(10.dp))
                .padding(12.dp)
        )
        return
    }

    // Ringkasan
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Ringkasan("Di Area Pabrik", d.diPabrik.size, Icons.Filled.Factory, PwbBlue, PwbStatusCard, Modifier.weight(1f))
        Ringkasan("Mendekati", d.mendekati.size, Icons.Filled.LocalShipping, Amber, AmberBg, Modifier.weight(1f))
    }

    // Peta: pabrik + lingkaran area + semua truk
    Spacer(Modifier.height(14.dp))
    val semua = d.diPabrik + d.mendekati
    val peta = remember(d) {
        TrackingMapData(
            pins = listOf(MapPin("stop", d.pabrik.nama, null, d.pabrik.lat!!, d.pabrik.lng!!)),
            trucks = semua.map { MapTruck("${it.plat} – ${it.namaSupir}", it.diperbaruiLabel, it.lat, it.lng) }
        )
    }
    var refit by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFE8EDF3))
    ) {
        PwbTrackingMap(
            data = peta,
            interactive = true,
            refitKey = refit,
            radiusPabrikM = d.pabrik.radiusPabrikM.toDouble(),
            modifier = Modifier.fillMaxSize()
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(42.dp)
                .shadow(4.dp, CircleShape)
                .background(Color.White, CircleShape)
                .clickable { refit++ }
        ) {
            Icon(Icons.Filled.NearMe, contentDescription = "Pusatkan peta", tint = PwbNavy, modifier = Modifier.size(22.dp))
        }
    }

    // Daftar truk di area pabrik
    Judul("Di Area Pabrik", d.diPabrik.size)
    if (d.diPabrik.isEmpty()) {
        TeksKosong("Belum ada truk di area pabrik.")
    } else {
        d.diPabrik.forEach { TrukCard(it, diPabrik = true) }
    }

    // Daftar truk yang mendekati
    Judul("Mendekati Pabrik", d.mendekati.size, subjudul = "dalam ±${d.pabrik.jarakDekatM / 1000} km")
    if (d.mendekati.isEmpty()) {
        TeksKosong("Belum ada truk yang mendekati pabrik.")
    } else {
        d.mendekati.forEach { TrukCard(it, diPabrik = false) }
    }

    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            "Diperbarui otomatis tiap 30 detik. Posisi truk dikirim HP supir tiap 15 menit saat dekat pabrik.",
            color = PwbHint, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang", tint = PwbNavy) }
    }
}

@Composable
private fun Ringkasan(label: String, jumlah: Int, icon: ImageVector, warna: Color, latar: Color, modifier: Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(latar, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Icon(icon, null, tint = warna, modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(jumlah.toString(), color = warna, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
            Text(label, color = PwbTextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Judul(teks: String, jumlah: Int, subjudul: String? = null) {
    Spacer(Modifier.height(20.dp))
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)) {
        Text("$teks ($jumlah)", color = PwbNavy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (subjudul != null) {
            Spacer(Modifier.width(6.dp))
            Text(subjudul, color = PwbHint, fontSize = 12.sp)
        }
    }
}

@Composable
private fun TeksKosong(teks: String) {
    Text(
        teks,
        color = PwbHint, fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(14.dp))
            .padding(16.dp)
    )
}

@Composable
private fun TrukCard(t: CheckerApi.Truk, diPabrik: Boolean) {
    val context = LocalContext.current
    val warna = if (diPabrik) PwbBlue else Amber

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = PwbNavy.copy(alpha = 0.12f))
            .background(Color.White, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .background(warna.copy(alpha = 0.12f), CircleShape)
        ) {
            Icon(Icons.Filled.LocalShipping, null, tint = warna, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t.namaSupir, color = PwbNavy, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${t.plat} · ${t.jenis}", color = PwbNavy, fontSize = 14.sp)
            t.pesanan?.let { p ->
                Text(p.statusLabel + (p.penjual?.let { " · Penjual: $it" } ?: ""), color = PwbTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Muatan yang akan dimuat supir
                Column(
                    Modifier
                        .padding(vertical = 6.dp)
                        .fillMaxWidth()
                        .background(PwbNavy.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("MUATAN", color = PwbTextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    if (p.barang.isEmpty()) {
                        Text(p.muatan, color = PwbNavy, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    } else {
                        p.barang.forEach { b ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    b.nama + (b.kode?.let { " ($it)" } ?: ""),
                                    color = PwbNavy, fontSize = 13.5.sp, modifier = Modifier.weight(1f)
                                )
                                b.jumlah?.let {
                                    Spacer(Modifier.width(8.dp))
                                    Text(it, color = PwbNavy, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                p.perusahaanTujuan?.let {
                    Text("Tujuan: $it", color = PwbTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } ?: Text("Tidak ada pesanan aktif", color = PwbHint, fontSize = 12.sp)
            Text(
                (if (diPabrik) "Di area pabrik" else "±${t.jarakLabel} dari pabrik") + " · ${t.diperbaruiLabel}",
                color = warna, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (t.teleponSupir != null) {
            IconButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${t.teleponSupir}")))
            }) {
                Icon(Icons.Filled.Call, contentDescription = "Telepon supir", tint = PwbNavy)
            }
        }
    }
}

/* ======================= Notifikasi ======================= */

@Composable
private fun DaftarNotifikasi(daftar: List<CheckerApi.Notifikasi>, isLoading: Boolean, onRefresh: () -> Unit) {
    Text("Notifikasi", color = PwbNavy, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 6.dp))
    Text("Truk mendekati, tiba di, dan keluar dari pabrik", color = PwbTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, bottom = 12.dp))

    if (daftar.isEmpty()) {
        if (isLoading) Loading()
        else Kosong(Icons.Outlined.Notifications, "Belum ada notifikasi", "Notifikasi muncul saat ada truk mendekati atau masuk area pabrik.", onRefresh)
        return
    }

    daftar.forEach { n ->
        val (icon, warna) = when (n.jenis) {
            "tiba" -> Icons.Filled.Factory to PwbBlue
            "keluar" -> Icons.AutoMirrored.Filled.Logout to GreenText
            else -> Icons.Filled.LocalShipping to Amber
        }
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .background(Color.White, RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).background(warna.copy(alpha = 0.12f), CircleShape)
            ) { Icon(icon, null, tint = warna, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(n.judul, color = PwbNavy, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(n.pesan, color = PwbTextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Text(n.waktuLabel, color = PwbHint, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/* ======================= Umum ======================= */

@Composable
private fun Loading() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 80.dp)) {
        CircularProgressIndicator(color = PwbNavy)
    }
}

@Composable
private fun Kosong(icon: ImageVector, judul: String, teks: String, onRefresh: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = 50.dp, start = 12.dp, end = 12.dp)
    ) {
        Icon(icon, null, tint = PwbNavy.copy(alpha = 0.35f), modifier = Modifier.size(80.dp))
        Spacer(Modifier.height(14.dp))
        Text(judul, color = PwbNavy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(teks, color = PwbTextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(10.dp)) {
            Icon(Icons.Filled.Refresh, null, tint = PwbNavy)
            Spacer(Modifier.width(8.dp))
            Text("Muat ulang", color = PwbNavy, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .height(64.dp)
    ) {
        BottomItem(Icons.Filled.Home, "Beranda", selected == 0, Modifier.weight(1f)) { onSelect(0) }
        BottomItem(Icons.Outlined.Notifications, "Notifikasi", selected == 1, Modifier.weight(1f)) { onSelect(1) }
    }
}

@Composable
private fun BottomItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) PwbBlue else PwbNavInactive
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.fillMaxHeight().clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(28.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
