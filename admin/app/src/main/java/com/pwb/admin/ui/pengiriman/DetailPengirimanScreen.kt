package com.pwb.admin.ui.pengiriman

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.DetailPengiriman
import com.pwb.admin.data.Riwayat
import com.pwb.admin.ui.komponen.Aksi
import com.pwb.admin.ui.komponen.BarisInfo
import com.pwb.admin.ui.komponen.ChipStatus
import com.pwb.admin.ui.komponen.Inisial
import com.pwb.admin.ui.komponen.IsiMuat
import com.pwb.admin.ui.komponen.JudulBagian
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.Konfirmasi
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.Pemisah
import com.pwb.admin.ui.komponen.TombolAksi
import com.pwb.admin.ui.komponen.TombolUtama
import com.pwb.admin.ui.komponen.rememberMuat
import com.pwb.admin.ui.peta.DataPeta
import com.pwb.admin.ui.peta.PetaPengiriman
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbGreen
import com.pwb.admin.ui.theme.PwbHint
import com.pwb.admin.ui.theme.PwbLine
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbRedText
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DetailPengirimanScreen(id: Int) {
    val sesi = LocalSesi.current
    val m = rememberMuat(id, sesi.versiData) { AdminApi.detailPengiriman(it, id) }
    var menu by remember { mutableStateOf(false) }
    var tanyaHapus by remember { mutableStateOf(false) }
    var tanyaSelesai by remember { mutableStateOf(false) }
    var tanyaSj by remember { mutableStateOf(false) }
    var proses by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Posisi truk diperbarui otomatis tiap 30 detik
    // Detail terbuka → truk pengiriman ini masuk MODE LIVE (lokasi tiap 5 detik)
    LaunchedEffect(id) { while (true) { delay(5_000); m.ulang() } }

    fun jalankan(aksi: suspend () -> String, setelah: () -> Unit = {}) {
        scope.launch {
            proses = true
            try {
                sesi.info(aksi())
                sesi.dataBerubah()
                setelah()
            } catch (e: AdminApi.ApiException) {
                if (e.isUnauthorized) sesi.keluar(e.message) else sesi.info(e.message ?: "Gagal")
            } finally {
                proses = false
            }
        }
    }

    val d = m.data
    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar(
            judul = d?.p?.ringkas?.noResi ?: "Detail Pengiriman",
            subjudul = d?.p?.ringkas?.let { "${it.statusLabel} · ${it.pelanggan}" },
            onKembali = sesi.tutup,
        ) {
            IconButton(onClick = { m.ulang() }) { Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White) }
            if (d != null) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Menu", tint = Color.White) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Ubah pengiriman") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null) },
                            onClick = { menu = false; sesi.buka(Layar.FormPengiriman(id)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus pengiriman", color = PwbRed) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = PwbRed) },
                            onClick = { menu = false; tanyaHapus = true }
                        )
                    }
                }
            }
        }

        IsiMuat(m) { data -> IsiDetail(data, proses, onSelesai = { tanyaSelesai = true }, onKirimSj = { tanyaSj = true }) }
    }

    if (tanyaHapus && d != null) {
        Konfirmasi(
            "Hapus pengiriman?", "Pengiriman ${d.p.ringkas.noResi} beserta riwayatnya akan dihapus permanen.", "Hapus",
            onYa = { tanyaHapus = false; jalankan({ AdminApi.hapusPengiriman(sesi.token, id) }) { sesi.tutup() } },
            onBatal = { tanyaHapus = false }, bahaya = true
        )
    }
    if (tanyaSj && d != null) {
        Konfirmasi(
            "Kirim surat jalan?",
            "Surat jalan ${d.p.ringkas.noResi} dikirim ke WhatsApp ${d.p.kontakPelanggan ?: d.p.ringkas.pelanggan}" +
                (d.p.teleponPelanggan?.let { " ($it)" } ?: " — nomor WhatsApp pelanggan belum diisi") + ".",
            "Kirim",
            onYa = { tanyaSj = false; jalankan({ AdminApi.kirimSuratJalan(sesi.token, id) }) { m.ulang() } },
            onBatal = { tanyaSj = false }
        )
    }
    if (tanyaSelesai && d != null) {
        Konfirmasi(
            "Tandai selesai?", "Pengiriman ${d.p.ringkas.noResi} ditandai Terkirim dan truk kembali tersedia. Biasanya ini dilakukan supir dari aplikasinya.", "Tandai selesai",
            onYa = { tanyaSelesai = false; jalankan({ AdminApi.selesaikanPengiriman(sesi.token, id) }) { m.ulang() } },
            onBatal = { tanyaSelesai = false }
        )
    }
}

@Composable
private fun IsiDetail(d: DetailPengiriman, proses: Boolean, onSelesai: () -> Unit, onKirimSj: () -> Unit) {
    val context = LocalContext.current
    val p = d.p
    val r = p.ringkas
    var refit by remember { mutableStateOf(0) }
    val dataPeta = remember(d.petaJson, d.jejak) { DataPeta.dari(d.petaJson, d.jejak) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

        // Status singkat
        item {
            Kartu {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Status", fontSize = 12.5.sp, color = PwbTextSecondary)
                        Spacer(Modifier.height(4.dp))
                        ChipStatus(r.statusLabel, r.warna)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Update terakhir", fontSize = 12.5.sp, color = PwbTextSecondary)
                        Text(p.updateRelatif ?: "-", fontWeight = FontWeight.Bold, color = PwbText)
                        if (p.updateTerakhir != null) Text(p.updateTerakhir, fontSize = 11.5.sp, color = PwbHint)
                    }
                }
                val selesai = d.riwayat.count { it.selesai }
                if (d.riwayat.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        d.riwayat.forEach {
                            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(if (it.selesai) PwbNavy else PwbLine))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("$selesai dari ${d.riwayat.size} tahap", fontSize = 12.sp, color = PwbTextSecondary)
                }
            }
        }

        // Peta
        item {
            Kartu(padding = 0.dp) {
                Box(Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))) {
                    PetaPengiriman(dataPeta, Modifier.fillMaxSize(), refitKey = refit)
                    IconButton(
                        onClick = { refit++ },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape).background(Color.White)
                    ) { Icon(Icons.Filled.CenterFocusStrong, "Pusatkan", tint = PwbNavy) }
                }
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Garis(Color(0xFF1553B5), "Rute rencana")
                    if (d.jejak.size > 1) Garis(Color(0xFFF97316), "Jejak GPS")
                    Garis(Color(0xFF06316B), "Posisi truk")
                }
            }
        }

        // Info
        item {
            JudulBagian("Informasi")
            Kartu {
                BarisInfo("Pelanggan", r.pelanggan)
                BarisInfo("Asal", r.asal)
                BarisInfo("Tujuan", r.tujuan)
                BarisInfo("Rute", p.rute)
                p.penjual?.let { BarisInfo("Penjual", it) }
                if (p.barang.isEmpty()) BarisInfo("Muatan", r.muatan)
                p.barang.forEachIndexed { i, b ->
                    BarisInfo(if (i == 0) "Barang" else "", listOfNotNull(b.nama, b.kode.ifBlank { null }?.let { "[$it]" }, b.jumlah.ifBlank { null }?.let { "· $it" }).joinToString(" "))
                }
                BarisInfo("Tanggal kirim", r.tanggalKirim)
                BarisInfo("Estimasi tiba", p.estimasiTiba)
                BarisInfo("Armada", listOfNotNull(p.jenisTruk, r.plat).joinToString(" ").ifBlank { "Belum ditentukan" })
            }
        }

        // Kontak cepat
        item {
            JudulBagian("Hubungi")
            Kartu {
                Kontak(
                    nama = p.supir ?: "Belum ada supir", peran = "Supir" + (r.plat?.let { " · $it" } ?: ""),
                    telepon = p.teleponSupir, sapaan = "Halo ${p.supir ?: ""}, terkait pengiriman ${r.noResi}: "
                )
                Pemisah(Modifier.padding(vertical = 10.dp))
                Kontak(
                    nama = p.kontakPelanggan ?: r.pelanggan, peran = r.pelanggan,
                    telepon = p.teleponPelanggan, sapaan = "Yth. ${p.kontakPelanggan ?: r.pelanggan}, ",
                    email = p.emailPelanggan, subjekEmail = "Pengiriman ${r.noResi}"
                )
            }
        }

        // Riwayat
        item {
            JudulBagian("Riwayat perjalanan")
            Kartu { d.riwayat.forEachIndexed { i, rw -> BarisRiwayat(rw, i == d.riwayat.lastIndex) } }
        }

        // Foto bukti dari supir
        item {
            JudulBagian("Foto bukti dari supir (${d.fotoBukti.size})")
            Kartu {
                if (d.fotoBukti.isEmpty()) {
                    Text("Belum ada foto. Supir mengirim foto dari aplikasinya saat barang sampai.", fontSize = 13.sp, color = PwbTextSecondary)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        d.fotoBukti.forEach { f ->
                            GambarUrl(
                                f.url,
                                Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                    .clickable { Aksi.bukaLink(context, f.url) }
                            )
                        }
                        repeat(5 - d.fotoBukti.size.coerceAtMost(5)) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Keterangan foto terakhir (waktu & alamat juga tercetak di fotonya)
                    val akhir = d.fotoBukti.last()
                    Text(akhir.waktuLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PwbText)
                    akhir.alamat?.let { Text(it, fontSize = 12.5.sp, color = PwbTextSecondary) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        akhir.peta?.let { TombolAksi("Lihat di peta", Icons.Filled.Link, { Aksi.bukaLink(context, it) }, Modifier.weight(1f)) }
                    }
                    Text("Ketuk foto untuk memperbesar", fontSize = 11.5.sp, color = PwbHint, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        // Surat jalan (otomatis dikirim ke WhatsApp pelanggan saat pengiriman dibuat)
        item {
            JudulBagian("Surat jalan")
            Kartu {
                Text(p.suratJalanNo ?: "SJ/${r.noResi}", fontWeight = FontWeight.Bold, color = PwbText)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (p.suratJalanWaOk) Icons.Filled.Check else Icons.Filled.Chat, null,
                        tint = if (p.suratJalanWaOk) PwbGreen else if (p.suratJalanWa != null) PwbRedText else PwbHint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        p.suratJalanWa ?: "Belum dikirim lewat WhatsApp",
                        fontSize = 12.5.sp,
                        color = if (p.suratJalanWaOk) PwbGreen else if (p.suratJalanWa != null) PwbRedText else PwbTextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (p.ttdPenerima != null) Icons.Filled.Check else Icons.Filled.Edit, null,
                        tint = if (p.ttdPenerima != null) PwbGreen else PwbHint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        p.ttdPenerima?.let { "Ditandatangani penerima: $it" } ?: "Belum ditandatangani penerima",
                        fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                        color = if (p.ttdPenerima != null) PwbGreen else PwbTextSecondary
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TombolAksi("Lihat / cetak", Icons.Filled.Description, { Aksi.bukaLink(context, d.linkSuratJalan) }, Modifier.weight(1f))
                    TombolAksi(if (p.suratJalanWaOk) "Kirim ulang WA" else "Kirim ke WA", Icons.Filled.Chat, onKirimSj, Modifier.weight(1f), warna = PwbGreen)
                }
            }
        }

        // Laporan & bagikan
        item {
            JudulBagian("Laporan & bagikan")
            Kartu {
                Text(
                    if (r.status == "terkirim") "Pengiriman selesai. Kirim laporan PDF ke pelanggan lewat halaman laporan (email / WhatsApp)."
                    else "Bagikan link tracking supaya pelanggan bisa memantau sendiri.",
                    fontSize = 13.sp, color = PwbTextSecondary
                )
                if (p.laporanDikirim != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, null, tint = PwbGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Laporan terkirim ${p.laporanDikirim}", fontSize = 12.5.sp, color = PwbGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TombolAksi("Link tracking", Icons.Filled.Share, {
                        Aksi.bagikan(
                            context,
                            "Lacak pengiriman ${r.noResi} (${r.muatan}) dari PT Putra Wijaya Berjaya:\n${d.linkTracking}",
                            "Bagikan link tracking"
                        )
                    }, Modifier.weight(1f))
                    TombolAksi("Laporan PDF", Icons.Filled.PictureAsPdf, { Aksi.bukaLink(context, d.linkLaporan) }, Modifier.weight(1f),
                        warna = if (r.status == "terkirim") PwbGreen else PwbNavy)
                }
                Spacer(Modifier.height(8.dp))
                TombolAksi("Buka halaman tracking", Icons.Filled.Link, { Aksi.bukaLink(context, d.linkTracking) }, Modifier.fillMaxWidth())
            }
        }

        // Aksi
        if (r.status != "terkirim") {
            item {
                TombolUtama("Tandai pengiriman selesai", onSelesai, ikon = Icons.Filled.TaskAlt, memuat = proses, warna = PwbGreen)
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun Garis(warna: Color, teks: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(16.dp).height(4.dp).clip(RoundedCornerShape(50)).background(warna))
        Spacer(Modifier.width(6.dp))
        Text(teks, fontSize = 11.5.sp, color = PwbTextSecondary)
    }
}

@Composable
private fun Kontak(
    nama: String,
    peran: String,
    telepon: String?,
    sapaan: String,
    email: String? = null,
    subjekEmail: String = "",
) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Inisial(nama, 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nama, fontWeight = FontWeight.Bold, color = PwbText)
            Text(peran, fontSize = 12.5.sp, color = PwbTextSecondary)
            if (telepon != null) Text(telepon, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
        IconButton(onClick = { Aksi.telepon(context, telepon) }, enabled = telepon != null) {
            Icon(Icons.Filled.Call, "Telepon", tint = if (telepon != null) PwbNavy else PwbHint)
        }
        IconButton(onClick = { Aksi.whatsapp(context, telepon, sapaan) }, enabled = telepon != null) {
            Icon(Icons.Filled.Chat, "WhatsApp", tint = if (telepon != null) PwbGreen else PwbHint)
        }
        if (email != null) {
            IconButton(onClick = { Aksi.email(context, email, subjekEmail) }) { Icon(Icons.Filled.Email, "Email", tint = PwbNavy) }
        }
    }
}

@Composable
private fun BarisRiwayat(r: Riwayat, terakhir: Boolean) {
    Row {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(if (r.selesai) PwbNavy else PwbLine),
                contentAlignment = Alignment.Center
            ) {
                if (r.selesai) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            if (!terakhir) Box(Modifier.width(2.dp).height(36.dp).background(if (r.selesai) PwbNavy else PwbLine))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.padding(bottom = if (terakhir) 0.dp else 8.dp)) {
            Text(r.judul, fontWeight = FontWeight.Bold, color = if (r.selesai) PwbText else PwbHint, fontSize = 14.sp)
            if (r.waktu != null) Text(r.waktu, fontSize = 12.5.sp, color = Color(0xFF1D4ED8))
            if (r.lokasi != null) Text(r.lokasi, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
    }
}


/** Gambar dari link website, dimuat di latar dan disimpan sementara di memori. */
private object CacheGambar : android.util.LruCache<String, android.graphics.Bitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: android.graphics.Bitmap) = value.byteCount
}

@Composable
private fun GambarUrl(url: String, modifier: Modifier = Modifier) {
    val kunci = url.substringBefore('?')
    val bmp by produceState<android.graphics.Bitmap?>(CacheGambar.get(kunci), url) {
        if (value == null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val bytes = java.net.URL(url).openStream().use { it.readBytes() }
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var s = 1
                while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 300) s *= 2
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = s })
            }.getOrNull()?.also { CacheGambar.put(kunci, it) }
        }
    }
    Box(modifier.background(PwbLine), contentAlignment = Alignment.Center) {
        bmp?.let {
            androidx.compose.foundation.Image(
                it.asImageBitmap(), contentDescription = "Foto bukti",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
        } ?: CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = PwbNavy)
    }
}
