package com.pwb.app.ui.home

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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import com.pwb.app.R
import com.pwb.app.data.FotoBukti
import com.pwb.app.data.PwbApi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.asImageBitmap
import com.pwb.app.ui.theme.*

/**
 * Halaman Data Perjalanan. Semua isi diambil dari server (diatur admin di dashboard website).
 *
 * @param pesanan  pesanan aktif; null = admin belum memberi pesanan
 * @param isLoading sedang memuat data
 * @param isFinishing sedang mengirim "Selesaikan Pesanan"
 * @param error pesan error terakhir (internet putus, dll.)
 */
@Composable
fun HomeScreen(
    pesanan: PwbApi.Pesanan?,
    namaSupir: String?,
    isLoading: Boolean,
    isFinishing: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onFinishOrder: (PwbApi.Pesanan) -> Unit,
    onLogout: () -> Unit,
    onNotificationClick: () -> Unit = {},
    /** true = ada syarat pelacakan yang belum beres (izin, GPS, baterai…) */
    pelacakanBermasalah: Boolean = false,
    /** Foto bukti pengiriman */
    mengirimFoto: Boolean = false,
    fotoError: String? = null,
    /** Uri foto + true bila dari kamera (false = galeri) */
    onKirimFoto: (Uri, Boolean) -> Unit = { _, _ -> },
    onHapusFoto: (PwbApi.Foto) -> Unit = {},
) {
    val context = LocalContext.current
    var confirmFinish by remember { mutableStateOf(false) }

    // Kamera: hasil disimpan ke file sementara (lihat FotoBukti.fileKamera)
    var uriKamera by remember { mutableStateOf<Uri?>(null) }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { berhasil ->
        val u = uriKamera
        if (berhasil && u != null) onKirimFoto(u, true)
    }
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) onKirimFoto(u, false)
    }
    var kameraError by remember { mutableStateOf<String?>(null) }
    fun jalankanKamera() {
        kameraError = try {
            val (_, u) = FotoBukti.fileKamera(context)
            uriKamera = u
            kamera.launch(u)
            null
        } catch (e: IllegalArgumentException) {
            // FileProvider belum mengenal folder foto/ → res/xml/file_paths.xml belum diperbarui
            "Kamera belum bisa dipakai (file_paths.xml belum diperbarui). Sementara pakai tombol Galeri."
        } catch (e: android.content.ActivityNotFoundException) {
            "Aplikasi kamera tidak ditemukan di HP ini. Pakai tombol Galeri."
        } catch (e: SecurityException) {
            "Izin kamera ditolak. Izinkan di Pengaturan > Aplikasi > PWB > Izin > Kamera."
        } catch (e: Exception) {
            "Kamera tidak bisa dibuka: ${e.message ?: e.javaClass.simpleName}"
        }
    }
    val izinKamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
        if (diizinkan) jalankanKamera()
        else kameraError = "Izin kamera ditolak. Izinkan di Pengaturan > Aplikasi > PWB > Izin > Kamera."
    }
    val bukaKamera = {
        // Izin kamera wajib diminta bila tercantum di manifest (termasuk yang ditambahkan library lain)
        if (FotoBukti.perluIzinKamera(context)) izinKamera.launch(android.Manifest.permission.CAMERA)
        else jalankanKamera()
    }
    var confirmLogout by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PwbNavy,
        bottomBar = { PwbBottomBar() }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = inner.calculateBottomPadding())
                .background(PwbNavy)
        ) {
            // ===== Header biru =====
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_pwb_white),  // TODO: logo PWB putih
                    contentDescription = "Logo PWB",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(64.dp)
                        .height(40.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "PUTRA WIJAYA BERJAYA",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp
                    )
                    Text(
                        "Logistics & Distribution",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp
                    )
                }
                // Cek Pelacakan (titik merah = ada pengaturan yang belum beres)
                IconButton(onClick = onNotificationClick) {
                    Box {
                        Icon(
                            Icons.Filled.MyLocation,
                            contentDescription = "Cek Pelacakan",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        if (pelacakanBermasalah) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(PwbRed)
                            )
                        }
                    }
                }
                IconButton(onClick = { confirmLogout = true }) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Keluar",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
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
                if (pelacakanBermasalah) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PwbRed.copy(alpha = 0.10f))
                            .clickable(onClick = onNotificationClick)
                            .padding(14.dp)
                    ) {
                        Icon(Icons.Filled.Warning, null, tint = PwbRed, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Pelacakan belum siap", color = PwbRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Lokasi truk bisa tidak terkirim. Ketuk untuk memperbaiki.", color = PwbRed, fontSize = 12.5.sp)
                        }
                        Text("Perbaiki", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(PwbRed).padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                }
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

                when {
                    pesanan != null -> PesananContent(
                        p = pesanan,
                        isFinishing = isFinishing,
                        onOpenMaps = { openGoogleMaps(context, navTarget(pesanan)) },
                        onFinish = { confirmFinish = true },
                        foto = {
                            FotoBuktiCard(
                                p = pesanan,
                                mengirim = mengirimFoto,
                                error = kameraError ?: fotoError,
                                onKamera = { bukaKamera() },
                                onGaleri = { kameraError = null; runCatching { galeri.launch("image/*") } },
                                onHapus = onHapusFoto,
                            )
                        }
                    )
                    isLoading -> Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 80.dp)
                    ) { CircularProgressIndicator(color = PwbNavy) }
                    else -> EmptyContent(namaSupir, onRefresh)
                }
            }
        }
    }

    if (confirmFinish && pesanan != null) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Selesaikan pesanan?") },
            text = {
                Column {
                    Text(
                        if (pesanan.sudahTiba)
                            "Pastikan muatan sudah diterima di ${pesanan.perusahaanTujuan}. Status pesanan ${pesanan.noResi} akan menjadi Terkirim."
                        else
                            "Truk belum terdeteksi tiba di lokasi ${pesanan.perusahaanTujuan}. Tetap selesaikan pesanan ${pesanan.noResi}?"
                    )
                    if (pesanan.fotoBukti.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Belum ada foto bukti pengiriman. Sebaiknya ambil foto barang yang sudah diterima dulu.",
                            color = PwbRed, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmFinish = false; onFinishOrder(pesanan) }) {
                    Text("Ya, selesai", color = PwbRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Batal") } }
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Keluar dari aplikasi?") },
            text = { Text("Lokasi truk tidak akan dikirim lagi sampai Anda login kembali.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onLogout() }) {
                    Text("Keluar", color = PwbRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun PesananContent(
    p: PwbApi.Pesanan,
    isFinishing: Boolean,
    onOpenMaps: () -> Unit,
    onFinish: () -> Unit,
    foto: @Composable () -> Unit = {},
) {
    Text(
        "Data Perjalanan",
        color = PwbNavy,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp)
    )
    Spacer(Modifier.height(6.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
    ) {
        Text(
            p.asal ?: "-",
            color = PwbNavy, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = PwbBlue,
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .size(32.dp)
        )
        Text(
            p.tujuan,
            color = PwbNavy, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
    Text(
        "No. Resi ${p.noResi}",
        color = PwbTextSecondary,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
    )

    Spacer(Modifier.height(14.dp))
    StatusCard(p.statusLabel, p.statusKeterangan, p.status)

    Spacer(Modifier.height(14.dp))
    InfoCard(p)

    Spacer(Modifier.height(14.dp))
    MapPreview(data = p.peta)

    Spacer(Modifier.height(14.dp))
    Button(
        onClick = onOpenMaps,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PwbNavy),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .background(Color.White, CircleShape)
        ) {
            Icon(Icons.Filled.Place, null, tint = Color(0xFF34A853), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text("Buka di Google Maps", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }

    Spacer(Modifier.height(14.dp))
    foto()

    Spacer(Modifier.height(12.dp))
    Button(
        onClick = onFinish,
        enabled = !isFinishing,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PwbRed, disabledContainerColor = PwbRed.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (isFinishing) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .background(Color.White, CircleShape)
            ) {
                Icon(Icons.Filled.Check, null, tint = PwbRed, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("Selesaikan Pesanan", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun EmptyContent(namaSupir: String?, onRefresh: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 60.dp, start = 12.dp, end = 12.dp)
    ) {
        Icon(Icons.Filled.LocalShipping, null, tint = PwbNavy.copy(alpha = 0.35f), modifier = Modifier.size(96.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            if (namaSupir != null) "Halo, $namaSupir" else "Halo",
            color = PwbNavy, fontSize = 20.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Belum ada pesanan aktif untuk truk Anda.\nPesanan akan muncul di sini setelah admin mengaturnya.",
            color = PwbTextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp
        )
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(10.dp)) {
            Icon(Icons.Filled.Refresh, null, tint = PwbNavy)
            Spacer(Modifier.width(8.dp))
            Text("Muat ulang", color = PwbNavy, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Navigasi ke koordinat pin tujuan; kalau belum ada, pakai nama perusahaan + kota tujuan. */
private fun navTarget(p: PwbApi.Pesanan): String =
    p.peta.pins.firstOrNull { it.type == "destination" }?.let { "${it.lat},${it.lng}" }
        ?: "${p.perusahaanTujuan} ${p.tujuan}"

@Composable
private fun StatusCard(label: String, keterangan: String, status: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp), ambientColor = PwbBlue.copy(alpha = 0.2f))
            .background(PwbStatusCard, RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Icon(
            Icons.Filled.LocalShipping,
            contentDescription = null,
            tint = PwbNavy,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(label, color = when (status) {
                "tertunda" -> PwbRed
                "menunggu", "menuju_pabrik", "muat" -> Color(0xFFB45309)   // amber, sama dengan badge website
                else -> PwbBlue
            }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                keterangan,
                color = PwbTextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun InfoCard(p: PwbApi.Pesanan) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp), ambientColor = PwbNavy.copy(alpha = 0.15f))
            .background(Color.White, RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        InfoRow(Icons.Filled.Person, "Nama Supir", p.namaSupir)
        InfoRow(Icons.Filled.Badge, "Plat Nomor Supir", p.plat)
        InfoRow(Icons.Filled.Business, "Perusahaan Tujuan", p.perusahaanTujuan)
        InfoRow(Icons.Filled.Scale, "Muatan", p.muatan)
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = PwbNavy, modifier = Modifier.size(36.dp))
        Spacer(Modifier.width(22.dp))
        Column {
            Text(label, color = PwbTextSecondary, fontSize = 15.sp)
            Text(value, color = PwbNavy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MapPreview(data: TrackingMapData) {
    var refit by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFE8EDF3))
    ) {
        // Peta OpenStreetMap — sama seperti halaman Tracking di website.
        // Geser dengan 1 jari, zoom dengan cubit 2 jari / ketuk 2x / tombol +-.
        PwbTrackingMap(
            data = data,
            interactive = true,
            refitKey = refit,
            modifier = Modifier.fillMaxSize()
        )

        // Tombol pusatkan ulang ke semua titik
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(46.dp)
                .shadow(4.dp, CircleShape)
                .background(Color.White, CircleShape)
                .clickable { refit++ }
        ) {
            Icon(Icons.Filled.NearMe, contentDescription = "Pusatkan peta", tint = PwbNavy, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun PwbBottomBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .height(64.dp)
    ) {
        BottomItem(
            icon = Icons.Filled.Home, label = "Beranda",
            selected = true, modifier = Modifier.weight(1f)
        ) { }
    }
}

@Composable
private fun BottomItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val color = if (selected) PwbBlue else PwbNavInactive
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(28.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

private fun openGoogleMaps(context: android.content.Context, query: String) {
    val uri = Uri.parse("google.navigation:q=" + Uri.encode(query))
    val intent = Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps")
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        // fallback ke browser jika Google Maps tidak terpasang
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query)))
        )
    }
}



/** Foto bukti pengiriman: ambil dari kamera / galeri, lihat yang sudah terkirim, hapus bila salah. */
@Composable
private fun FotoBuktiCard(
    p: PwbApi.Pesanan,
    mengirim: Boolean,
    error: String?,
    onKamera: () -> Unit,
    onGaleri: () -> Unit,
    onHapus: (PwbApi.Foto) -> Unit,
) {
    var hapus by remember { mutableStateOf<PwbApi.Foto?>(null) }
    val penuh = p.fotoBukti.size >= p.maksFoto

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = PwbNavy.copy(alpha = 0.12f))
            .background(Color.White, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.PhotoCamera, null, tint = PwbNavy, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Foto Bukti Pengiriman", color = PwbNavy, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${p.fotoBukti.size}/${p.maksFoto}", color = PwbTextSecondary, fontSize = 13.sp)
        }
        Text(
            "Setelah sampai, foto barang yang sudah diturunkan / surat jalan yang diterima.",
            color = PwbTextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
        )

        if (p.fotoBukti.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                p.fotoBukti.forEach { f ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE8EDF5))
                            .clickable { hapus = f }
                    ) {
                        GambarUrl(f.url, Modifier.fillMaxSize())
                    }
                }
                // Isi sisa tempat supaya ukuran kotak tetap sama
                repeat(p.maksFoto - p.fotoBukti.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (error != null) {
            Text(error, color = PwbRed, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 8.dp))
        }

        if (mengirim) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                CircularProgressIndicator(color = PwbNavy, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Mengirim foto…", color = PwbNavy, fontSize = 14.sp)
            }
        } else if (!penuh) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onKamera,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PwbNavy),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.PhotoCamera, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ambil Foto", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onGaleri,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, null, tint = PwbNavy, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Galeri", color = PwbNavy, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            Text("Foto sudah maksimal. Ketuk foto untuk menghapus bila ingin mengganti.", color = PwbTextSecondary, fontSize = 12.5.sp)
        }
    }

    hapus?.let { f ->
        AlertDialog(
            onDismissRequest = { hapus = null },
            title = { Text("Foto bukti") },
            text = {
                Column {
                    GambarUrl(f.url, Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(8.dp)), sisi = 900)
                    Spacer(Modifier.height(6.dp))
                    Text(f.waktuLabel, fontSize = 13.sp, color = PwbNavy, fontWeight = FontWeight.Bold)
                    f.alamat?.let { Text(it, fontSize = 12.sp, color = PwbTextSecondary) }
                }
            },
            confirmButton = {
                TextButton(onClick = { hapus = null; onHapus(f) }) { Text("Hapus foto", color = PwbRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { hapus = null }) { Text("Tutup") } }
        )
    }
}

/** Gambar dari link website (dimuat di latar, disimpan sementara di memori). */
@Composable
private fun GambarUrl(url: String, modifier: Modifier = Modifier, sisi: Int = 300) {
    val bmp by produceState<android.graphics.Bitmap?>(null, url, sisi) { value = FotoBukti.thumbnail(url, sisi) }
    Box(modifier.background(Color(0xFFE8EDF5)), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), contentDescription = "Foto bukti", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            CircularProgressIndicator(color = PwbNavy, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        }
    }
}
