package com.pwb.admin.ui.komponen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbHint
import com.pwb.admin.ui.theme.PwbLine
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import com.pwb.admin.ui.theme.warnaStatus

/* ===================== Kerangka layar ===================== */

/** Kepala layar biru tua dengan judul, subjudul, tombol kembali (opsional) dan aksi di kanan. */
@Composable
fun KepalaLayar(
    judul: String,
    subjudul: String? = null,
    onKembali: (() -> Unit)? = null,
    aksi: @Composable RowScope.() -> Unit = {},
) {
    Surface(color = PwbNavy, contentColor = Color.White) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = if (onKembali != null) 4.dp else 20.dp, end = 8.dp, top = 10.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onKembali != null) {
                IconButton(onClick = onKembali) { Icon(Icons.Filled.ArrowBack, "Kembali", tint = Color.White) }
            }
            Column(Modifier.weight(1f)) {
                Text(judul, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subjudul != null) {
                    Text(subjudul, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            aksi()
        }
    }
}

/** Kartu putih bersudut membulat dengan garis tepi tipis. */
@Composable
fun Kartu(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, PwbLine, RoundedCornerShape(16.dp))
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(padding)
    Column(m, content = content)
}

@Composable
fun JudulBagian(teks: String, modifier: Modifier = Modifier, aksi: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(teks, style = MaterialTheme.typography.titleMedium, color = PwbText, modifier = Modifier.weight(1f))
        aksi()
    }
}

/* ===================== Status ===================== */

@Composable
fun ChipStatus(label: String, warna: String?, modifier: Modifier = Modifier) {
    val (teks, latar) = warnaStatus(warna)
    Text(
        label,
        modifier = modifier.clip(RoundedCornerShape(50)).background(latar).padding(horizontal = 10.dp, vertical = 4.dp),
        color = teks, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1
    )
}

/** Lingkaran berisi ikon (untuk daftar & angka ringkasan). */
@Composable
fun IkonBulat(ikon: ImageVector, warna: Color, latar: Color, ukuran: Dp = 40.dp) {
    Box(Modifier.size(ukuran).clip(CircleShape).background(latar), contentAlignment = Alignment.Center) {
        Icon(ikon, null, tint = warna, modifier = Modifier.size(ukuran * 0.5f))
    }
}

/** Lingkaran berisi huruf depan nama. */
@Composable
fun Inisial(nama: String, ukuran: Dp = 40.dp, latar: Color = Color(0xFFDCEAFB), warna: Color = PwbNavy) {
    val huruf = nama.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
    Box(Modifier.size(ukuran).clip(CircleShape).background(latar), contentAlignment = Alignment.Center) {
        Text(huruf, color = warna, fontWeight = FontWeight.ExtraBold, fontSize = (ukuran.value * 0.36f).sp)
    }
}

/** Baris label : nilai pada kartu detail. */
@Composable
fun BarisInfo(label: String, nilai: String?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = PwbTextSecondary, fontSize = 13.5.sp, modifier = Modifier.width(118.dp))
        Text(nilai?.ifBlank { null } ?: "-", color = PwbText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
}

/* ===================== Keadaan: memuat, kosong, gagal ===================== */

@Composable
fun Memuat(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = PwbNavy, strokeWidth = 3.dp)
    }
}

@Composable
fun Kosong(teks: String, ikon: ImageVector = Icons.Filled.Inbox, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IkonBulat(ikon, PwbHint, Color(0xFFE8EDF5), 64.dp)
        Spacer(Modifier.height(12.dp))
        Text(teks, color = PwbTextSecondary, fontSize = 14.sp)
    }
}

@Composable
fun Gagal(pesan: String, onUlang: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IkonBulat(Icons.Filled.CloudOff, PwbRed, Color(0xFFFEE2E2), 64.dp)
        Spacer(Modifier.height(12.dp))
        Text(pesan, color = PwbText, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onUlang, shape = RoundedCornerShape(12.dp)) { Text("Coba lagi") }
    }
}

/** Tampilkan data kalau ada; kalau belum ada tampilkan memuat / gagal. Data lama tetap tampil saat memuat ulang. */
@Composable
fun <T> IsiMuat(m: Muat<T>, isi: @Composable (T) -> Unit) {
    val data = m.data
    when {
        data != null -> isi(data)
        m.gagal != null -> Gagal(m.gagal ?: "", onUlang = { m.ulang() })
        else -> Memuat()
    }
}

/* ===================== Isian & tombol ===================== */

@Composable
fun Isian(
    nilai: String,
    onUbah: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    petunjuk: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    baris: Int = 1,
    wajib: Boolean = false,
    keterangan: String? = null,
) {
    Column(modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(label + if (wajib) " *" else "", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PwbText, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value = nilai,
            onValueChange = onUbah,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            placeholder = petunjuk?.let { { Text(it, color = PwbHint) } },
            singleLine = baris == 1,
            minLines = baris,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PwbNavy,
                unfocusedBorderColor = PwbLine,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
            ),
        )
        if (keterangan != null) Text(keterangan, fontSize = 12.sp, color = PwbTextSecondary, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Kotak pilihan: ketuk → daftar pilihan (bisa dicari kalau banyak). */
@Composable
fun <T> Pilihan(
    label: String,
    terpilih: T?,
    pilihan: List<T>,
    teks: (T) -> String,
    onPilih: (T?) -> Unit,
    modifier: Modifier = Modifier,
    subTeks: ((T) -> String?)? = null,
    kosongBoleh: String? = null,
    wajib: Boolean = false,
) {
    var buka by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(label + if (wajib) " *" else "", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PwbText, modifier = Modifier.padding(bottom = 6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, PwbLine, RoundedCornerShape(12.dp))
                .clickable { buka = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                terpilih?.let(teks) ?: (kosongBoleh ?: "Pilih…"),
                color = if (terpilih == null) PwbHint else PwbText,
                fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Filled.ExpandMore, null, tint = PwbTextSecondary)
        }
    }
    if (buka) {
        DialogPilihan(
            judul = label,
            pilihan = pilihan,
            teks = teks,
            subTeks = subTeks,
            terpilih = terpilih,
            kosongBoleh = kosongBoleh,
            onPilih = { onPilih(it); buka = false },
            onTutup = { buka = false },
        )
    }
}

@Composable
private fun <T> DialogPilihan(
    judul: String,
    pilihan: List<T>,
    teks: (T) -> String,
    subTeks: ((T) -> String?)?,
    terpilih: T?,
    kosongBoleh: String?,
    onPilih: (T?) -> Unit,
    onTutup: () -> Unit,
) {
    var cari by remember { mutableStateOf("") }
    val tampil = if (cari.isBlank()) pilihan else pilihan.filter {
        teks(it).contains(cari, true) || (subTeks?.invoke(it)?.contains(cari, true) ?: false)
    }
    Dialog(onDismissRequest = onTutup) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
            Column(Modifier.padding(vertical = 16.dp).heightIn(max = 520.dp)) {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(judul, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onTutup) { Icon(Icons.Filled.Close, "Tutup") }
                }
                if (pilihan.size > 6) {
                    KotakCari(cari, { cari = it }, "Cari…", Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                }
                LazyColumn(contentPadding = PaddingValues(vertical = 4.dp)) {
                    if (kosongBoleh != null) {
                        item { BarisPilihan(kosongBoleh, null, terpilih == null) { onPilih(null) } }
                    }
                    items(tampil) { p -> BarisPilihan(teks(p), subTeks?.invoke(p), p == terpilih) { onPilih(p) } }
                    if (tampil.isEmpty()) item { Text("Tidak ditemukan", color = PwbHint, modifier = Modifier.padding(20.dp)) }
                }
            }
        }
    }
}

@Composable
private fun BarisPilihan(teks: String, sub: String?, aktif: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(teks, fontSize = 15.sp, fontWeight = if (aktif) FontWeight.Bold else FontWeight.Normal, color = PwbText)
            if (!sub.isNullOrBlank()) Text(sub, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
        if (aktif) Icon(Icons.Filled.Check, null, tint = PwbNavy)
    }
}

@Composable
fun KotakCari(nilai: String, onUbah: (String) -> Unit, petunjuk: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.dp, PwbLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = PwbHint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (nilai.isEmpty()) Text(petunjuk, color = PwbHint, fontSize = 14.5.sp)
            androidx.compose.foundation.text.BasicTextField(
                value = nilai,
                onValueChange = onUbah,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.5.sp, color = PwbText),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (nilai.isNotEmpty()) {
            Icon(Icons.Filled.Close, "Hapus", tint = PwbHint, modifier = Modifier.size(20.dp).clickable { onUbah("") })
        }
    }
}

/** Chip filter (bisa dipilih). */
@Composable
fun ChipPilih(teks: String, aktif: Boolean, onClick: () -> Unit, jumlah: Int? = null) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (aktif) PwbNavy else Color.White,
        border = if (aktif) null else BorderStroke(1.dp, PwbLine),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(teks, color = if (aktif) Color.White else PwbText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (jumlah != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    jumlah.toString(),
                    color = if (aktif) PwbNavy else Color.White,
                    fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (aktif) Color.White else PwbNavy).padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun TombolUtama(teks: String, onClick: () -> Unit, modifier: Modifier = Modifier, ikon: ImageVector? = null, memuat: Boolean = false, aktif: Boolean = true, warna: Color = PwbNavy) {
    Button(
        onClick = onClick,
        enabled = aktif && !memuat,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = warna),
    ) {
        if (memuat) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            if (ikon != null) { Icon(ikon, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
            Text(teks, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

/** Tombol kecil bergaris tepi dengan ikon, untuk baris aksi (Telepon, WhatsApp, Bagikan…). */
@Composable
fun TombolAksi(teks: String, ikon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, warna: Color = PwbNavy) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PwbLine),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(ikon, null, tint = warna, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(teks, color = warna, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun Konfirmasi(
    judul: String,
    pesan: String,
    tombol: String,
    onYa: () -> Unit,
    onBatal: () -> Unit,
    bahaya: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onBatal,
        title = { Text(judul, fontWeight = FontWeight.Bold) },
        text = { Text(pesan) },
        confirmButton = {
            TextButton(onClick = onYa) { Text(tombol, color = if (bahaya) PwbRed else PwbNavy, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onBatal) { Text("Batal", color = PwbTextSecondary) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
    )
}

@Composable
fun Pemisah(modifier: Modifier = Modifier) = HorizontalDivider(modifier, color = PwbLine)

/** Latar abu-abu kebiruan untuk isi layar. */
@Composable
fun LatarLayar(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(PwbBg), content = content)
}

@Suppress("unused")
val JarakAntarKartu = Arrangement.spacedBy(12.dp)
