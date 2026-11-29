package com.pwb.app.ui.cek

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pwb.app.location.Kesiapan
import com.pwb.app.location.LocationScheduler
import com.pwb.app.location.LocationSender
import com.pwb.app.location.LocationService
import com.pwb.app.ui.theme.PwbNavy
import com.pwb.app.ui.theme.PwbRed
import com.pwb.app.ui.theme.PwbTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Hijau = Color(0xFF15803D)
private val HijauMuda = Color(0xFFDCFCE7)
private val MerahMuda = Color(0xFFFEE2E2)
private val Garis = Color(0xFFDCE3F0)
private val Latar = Color(0xFFF4F7FC)
private val Teks = Color(0xFF14213D)

/**
 * Halaman "Cek Pelacakan": semua syarat supaya lokasi truk terkirim terus walau aplikasi ditutup,
 * masing-masing dengan tombol "Perbaiki". Diperiksa ulang setiap kembali dari Pengaturan HP.
 */
@Composable
fun CekPelacakanScreen(onTutup: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var butir by remember { mutableStateOf(Kesiapan.periksa(context)) }
    var versi by remember { mutableStateOf(0) }

    fun periksaUlang() { butir = Kesiapan.periksa(context); versi++ }

    BackHandler(onBack = onTutup)

    // Periksa ulang tiap halaman tampil lagi (setelah supir kembali dari Pengaturan HP) & tiap 3 detik
    LaunchedEffect(Unit) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                periksaUlang()
                if (Kesiapan.izinLokasi(context) && !LocationService.running) LocationService.start(context)
                delay(3_000)
            }
        }
    }

    val izinLokasi = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { periksaUlang() }
    val izinLatar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        LocationService.start(context)
        periksaUlang()
    }
    val izinNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { periksaUlang() }

    fun perbaiki(b: Kesiapan.Butir) {
        when (b.jenis) {
            Kesiapan.Jenis.IZIN_LOKASI, Kesiapan.Jenis.LOKASI_TEPAT -> {
                if (b.jenis == Kesiapan.Jenis.LOKASI_TEPAT && Kesiapan.izinLokasi(context)) {
                    // Sudah pernah memilih "perkiraan" → ubah di Pengaturan
                    runCatching { context.startActivity(Kesiapan.intentPengaturanAplikasi(context)) }
                } else {
                    izinLokasi.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            }
            Kesiapan.Jenis.SEPANJANG_WAKTU -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val ok = runCatching { izinLatar.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }.isSuccess
                    if (!ok) runCatching { context.startActivity(Kesiapan.intentPengaturanAplikasi(context)) }
                }
            }
            Kesiapan.Jenis.GPS_HP -> runCatching { context.startActivity(Kesiapan.intentGps()) }
            Kesiapan.Jenis.NOTIFIKASI -> {
                if (Build.VERSION.SDK_INT >= 33) izinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                else runCatching { context.startActivity(Kesiapan.intentNotifikasi(context)) }
            }
            Kesiapan.Jenis.BATERAI -> {
                val ok = runCatching { context.startActivity(Kesiapan.intentBaterai(context)) }.isSuccess
                if (!ok) runCatching { context.startActivity(Kesiapan.intentPengaturanAplikasi(context)) }
            }
            Kesiapan.Jenis.MULAI_OTOMATIS -> Kesiapan.bukaAutostart(context)
        }
    }

    val semuaOk = butir.all { it.ok }
    // Dibaca ulang setiap pemeriksaan (versi naik tiap 3 detik)
    val kirim = remember(versi) { LocationSender.waktuKirimTerakhir(context) }
    val gps = remember(versi) { LocationSender.waktuGpsTerakhir(context) }
    val antre = remember(versi) { LocationSender.jumlahAntrean(context) }
    val galat = remember(versi) { LocationSender.galatTerakhir(context) }
    val berjalan = remember(versi) { LocationService.running }

    Column(Modifier.fillMaxSize().background(Latar)) {
        // Kepala
        Row(
            Modifier.fillMaxWidth().background(PwbNavy).statusBarsPadding().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onTutup) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = Color.White) }
            Column {
                Text("Cek Pelacakan", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Pastikan semua hijau supaya posisi truk terkirim", color = Color.White.copy(alpha = 0.8f), fontSize = 12.5.sp)
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            // Ringkasan
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (semuaOk) HijauMuda else MerahMuda).padding(16.dp)
            ) {
                Column {
                    Text(
                        if (semuaOk) "✓ Pelacakan siap" else "⚠ Ada pengaturan yang belum beres",
                        fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = if (semuaOk) Hijau else PwbRed
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (semuaOk) "Aplikasi boleh ditutup. Lokasi truk tetap terkirim ke kantor."
                        else "Ketuk \"Perbaiki\" pada yang merah, lalu kembali ke halaman ini.",
                        fontSize = 13.5.sp, color = Teks
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Daftar syarat
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, Garis, RoundedCornerShape(16.dp))
            ) {
                butir.forEachIndexed { i, b ->
                    BarisButir(b, onPerbaiki = { perbaiki(b) }, onTandai = { Kesiapan.tandaiAutostart(context, it); periksaUlang() })
                    if (i < butir.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Garis))
                }
            }

            Spacer(Modifier.height(14.dp))

            // Status pengiriman
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, Garis, RoundedCornerShape(16.dp)).padding(16.dp)
            ) {
                Text("Status pengiriman lokasi", fontWeight = FontWeight.Bold, color = Teks, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                BarisStatus("Pelacakan", if (berjalan) "Berjalan" else "Belum berjalan", berjalan)
                BarisStatus("GPS terakhir", jamTanggal(gps) ?: "Belum ada", gps > 0)
                BarisStatus("Terkirim terakhir", jamTanggal(kirim) ?: "Belum pernah", kirim > 0)
                if (antre > 0) BarisStatus("Menunggu dikirim", "$antre lokasi", false)
                if (galat != null && antre > 0) {
                    Text("Penyebab: $galat", fontSize = 12.5.sp, color = PwbRed, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { LocationScheduler.sendNow(context); periksaUlang() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Filled.Send, null, tint = PwbNavy, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kirim lokasi sekarang", color = PwbNavy, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "Tips: kunci aplikasi PWB Supir di daftar aplikasi terbaru (ikon gembok) dan jangan pakai mode hemat daya ekstrem. " +
                    "Notifikasi \"Pelacakan aktif\" harus selalu ada.",
                fontSize = 12.5.sp, color = PwbTextSecondary
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onTutup,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PwbNavy),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (semuaOk) "Selesai" else "Tutup", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            Spacer(Modifier.height(16.dp).navigationBarsPadding())
        }
    }

}

@Composable
private fun BarisButir(b: Kesiapan.Butir, onPerbaiki: () -> Unit, onTandai: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(if (b.ok) HijauMuda else MerahMuda),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (b.ok) Icons.Filled.Check else Icons.Filled.PriorityHigh, null, tint = if (b.ok) Hijau else PwbRed, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(b.judul, fontWeight = FontWeight.Bold, color = Teks, fontSize = 14.5.sp)
            Text(b.keterangan, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        if (!b.bisaDicek) {
            // Tidak bisa dicek otomatis: buka pengaturan, lalu supir menandai sendiri
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TombolKecil("Buka", onPerbaiki)
                TombolKecil(if (b.ok) "Batal" else "Sudah", { onTandai(!b.ok) }, hijau = !b.ok)
            }
        } else if (!b.ok) {
            TombolKecil("Perbaiki", onPerbaiki)
        }
    }
}

@Composable
private fun TombolKecil(teks: String, onClick: () -> Unit, hijau: Boolean = false) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (hijau) Hijau else PwbNavy),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.height(34.dp)
    ) { Text(teks, fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun BarisStatus(label: String, nilai: String, baik: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, fontSize = 13.5.sp, color = PwbTextSecondary, modifier = Modifier.weight(1f))
        Text(nilai, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = if (baik) Teks else PwbRed)
    }
}

private fun jamTanggal(ms: Long): String? =
    if (ms > 0) SimpleDateFormat("d MMM, HH.mm", Locale("id")).format(Date(ms)) else null
