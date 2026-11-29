package com.pwb.admin.ui.lainnya

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.Akun
import com.pwb.admin.data.Notif
import com.pwb.admin.data.Pesan
import com.pwb.admin.data.SessionStore
import com.pwb.admin.ui.komponen.Aksi
import com.pwb.admin.ui.komponen.ChipStatus
import com.pwb.admin.ui.komponen.IkonBulat
import com.pwb.admin.ui.komponen.Inisial
import com.pwb.admin.ui.komponen.IsiMuat
import com.pwb.admin.ui.komponen.JudulBagian
import com.pwb.admin.ui.komponen.Kartu
import com.pwb.admin.ui.komponen.KepalaLayar
import com.pwb.admin.ui.komponen.Konfirmasi
import com.pwb.admin.ui.komponen.Kosong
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
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbRedBg
import com.pwb.admin.ui.theme.PwbText
import com.pwb.admin.ui.theme.PwbTextSecondary
import com.pwb.admin.update.AppUpdater
import kotlinx.coroutines.launch

/* ============================ Menu Lainnya ============================ */

@Composable
fun LainnyaScreen(onKeluar: () -> Unit) {
    val sesi = LocalSesi.current
    val context = LocalContext.current
    val r = rememberMuat(sesi.versiData) { AdminApi.ringkasan(it) }
    var tanyaKeluar by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar("Lainnya", "PWB Admin versi ${AppUpdater.versionNameTerpasang(context)}")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Kartu {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Inisial(sesi.admin.nama, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sesi.admin.nama, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = PwbText)
                        Text(if (sesi.admin.pemilik) "Pemilik website" else "Admin", fontSize = 13.sp, color = PwbTextSecondary)
                    }
                    if (sesi.admin.pemilik) ChipStatus("Pemilik", "blue")
                }
            }

            Spacer(Modifier.height(18.dp))
            JudulBagian("Kotak masuk")
            Kartu(padding = 0.dp) {
                MenuBaris(Icons.Filled.Notifications, "Notifikasi", "Riwayat kejadian penting") { sesi.buka(Layar.Notifikasi) }
                Pemisah()
                MenuBaris(Icons.Filled.Mail, "Pesan masuk", "Pesan dari formulir kontak website", r.data?.angka?.pesanBaru ?: 0) { sesi.buka(Layar.PesanMasuk) }
                if (sesi.admin.pemilik) {
                    Pemisah()
                    MenuBaris(Icons.Filled.VerifiedUser, "Persetujuan akun", "Setujui atau tolak admin baru", r.data?.angka?.akunMenunggu ?: 0) { sesi.buka(Layar.AkunAdmin) }
                }
            }

            Spacer(Modifier.height(18.dp))
            JudulBagian("Aplikasi")
            Kartu(padding = 0.dp) {
                MenuBaris(Icons.Filled.Settings, "Pengaturan notifikasi", "Pilih notifikasi yang muncul di HP") { sesi.buka(Layar.Pengaturan) }
                Pemisah()
                MenuBaris(Icons.Filled.Language, "Buka dashboard website", "Untuk foto truk, lokasi pabrik, update aplikasi") {
                    Aksi.bukaLink(context, AdminApi.SITE + "/dashboard")
                }
                Pemisah()
                MenuBaris(Icons.Filled.Info, "Tentang aplikasi", "PT Putra Wijaya Berjaya · versi ${AppUpdater.versionNameTerpasang(context)}") {}
            }

            Spacer(Modifier.height(18.dp))
            Kartu(padding = 0.dp, onClick = { tanyaKeluar = true }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IkonBulat(Icons.Filled.Logout, PwbRed, PwbRedBg, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Keluar", fontWeight = FontWeight.Bold, color = PwbRed, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (tanyaKeluar) {
        Konfirmasi("Keluar dari PWB Admin?", "Notifikasi tidak akan muncul lagi di HP ini sampai Anda login kembali.", "Keluar",
            onYa = { tanyaKeluar = false; onKeluar() }, onBatal = { tanyaKeluar = false }, bahaya = true)
    }
}

@Composable
private fun MenuBaris(ikon: ImageVector, judul: String, ket: String, lencana: Int = 0, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        IkonBulat(ikon, PwbNavy, Color(0xFFE6EEFB), 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(judul, fontWeight = FontWeight.Bold, color = PwbText, fontSize = 15.sp)
            Text(ket, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
        if (lencana > 0) {
            Text(
                lencana.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(PwbRed).padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.Filled.ChevronRight, null, tint = PwbHint)
    }
}

/* ============================ Notifikasi ============================ */

@Composable
fun NotifikasiScreen() {
    val sesi = LocalSesi.current
    val m = rememberMuat(sesi.versiData) { AdminApi.notifikasi(it) }
    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar("Notifikasi", "Kejadian penting terbaru", onKembali = sesi.tutup) {
            IconButton(onClick = { m.ulang() }) { Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White) }
        }
        IsiMuat(m) { daftar ->
            if (daftar.isEmpty()) Kosong("Belum ada notifikasi", Icons.Filled.Notifications)
            else LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    Kartu(padding = 0.dp) {
                        daftar.forEachIndexed { i, n ->
                            BarisNotif(n) {
                                when {
                                    n.pengirimanId != null -> sesi.buka(Layar.Detail(n.pengirimanId))
                                    n.jenis == "pesan" -> sesi.buka(Layar.PesanMasuk)
                                    n.jenis == "akun" -> sesi.buka(Layar.AkunAdmin)
                                }
                            }
                            if (i < daftar.lastIndex) Pemisah(Modifier.padding(start = 68.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarisNotif(n: Notif, onClick: () -> Unit) {
    val (ikon, warna, latar) = when (n.jenis) {
        "status" -> Triple(Icons.Filled.LocalShipping, PwbBlueText, PwbBlueBg)
        "pesan" -> Triple(Icons.Filled.Mail, PwbNavy, Color(0xFFE6EEFB))
        "akun" -> Triple(Icons.Filled.PersonAdd, PwbGreen, PwbGreenBg)
        "gps" -> Triple(Icons.Filled.GpsOff, PwbRed, PwbRedBg)
        else -> Triple(Icons.Filled.Schedule, PwbAmber, PwbAmberBg)
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.Top) {
        IkonBulat(ikon, warna, latar, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(n.judul, fontWeight = FontWeight.Bold, color = PwbText, fontSize = 14.5.sp)
            if (n.isi != null) Text(n.isi, fontSize = 13.sp, color = PwbTextSecondary)
            if (n.waktuLabel != null) Text(n.waktuLabel, fontSize = 11.5.sp, color = PwbHint, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/* ============================ Pesan masuk ============================ */

@Composable
fun PesanScreen() {
    val sesi = LocalSesi.current
    val scope = rememberCoroutineScope()
    val m = rememberMuat(sesi.versiData) { AdminApi.daftarPesan(it) }
    var dibuka by remember { mutableStateOf<Int?>(null) }
    var hapus by remember { mutableStateOf<Pesan?>(null) }

    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar("Pesan Masuk", m.data?.let { d -> "${d.count { !it.dibaca }} belum dibaca" }, onKembali = sesi.tutup) {
            IconButton(onClick = { m.ulang() }) { Icon(Icons.Filled.Refresh, "Segarkan", tint = Color.White) }
        }
        IsiMuat(m) { daftar ->
            if (daftar.isEmpty()) Kosong("Belum ada pesan", Icons.Filled.Mail)
            else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(daftar, key = { it.id }) { p ->
                    KartuPesan(
                        p, terbuka = dibuka == p.id,
                        onBuka = {
                            dibuka = if (dibuka == p.id) null else p.id
                            if (!p.dibaca) scope.launch {
                                runCatching { AdminApi.bacaPesan(sesi.token, p.id) }
                                m.data = m.data?.map { if (it.id == p.id) it.copy(dibaca = true) else it }
                            }
                        },
                        onHapus = { hapus = p }
                    )
                }
            }
        }
    }

    hapus?.let { p ->
        Konfirmasi("Hapus pesan?", "Pesan dari ${p.nama} akan dihapus.", "Hapus", bahaya = true,
            onBatal = { hapus = null },
            onYa = {
                hapus = null
                scope.launch {
                    try {
                        sesi.info(AdminApi.hapusPesan(sesi.token, p.id))
                        m.ulang()
                    } catch (e: AdminApi.ApiException) {
                        sesi.info(e.message ?: "Gagal")
                    }
                }
            })
    }
}

@Composable
private fun KartuPesan(p: Pesan, terbuka: Boolean, onBuka: () -> Unit, onHapus: () -> Unit) {
    val context = LocalContext.current
    Kartu(Modifier.animateContentSize(), onClick = onBuka) {
        Row(verticalAlignment = Alignment.Top) {
            Box {
                Inisial(p.nama, 42.dp)
                if (!p.dibaca) Box(Modifier.size(12.dp).clip(CircleShape).background(PwbRed).align(Alignment.TopEnd))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.nama, fontWeight = if (p.dibaca) FontWeight.SemiBold else FontWeight.ExtraBold, color = PwbText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.waktu ?: "", fontSize = 11.5.sp, color = PwbHint)
                }
                Text(p.subjek, fontWeight = FontWeight.SemiBold, color = PwbNavy, fontSize = 13.5.sp, maxLines = if (terbuka) 4 else 1, overflow = TextOverflow.Ellipsis)
                Text(p.isi, fontSize = 13.sp, color = PwbTextSecondary, maxLines = if (terbuka) 50 else 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (terbuka) {
            Spacer(Modifier.height(10.dp))
            Text(listOfNotNull(p.email, p.telepon).joinToString(" · "), fontSize = 12.5.sp, color = PwbTextSecondary)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TombolAksi("Email", Icons.Filled.Email, { Aksi.email(context, p.email, "Re: ${p.subjek}") }, Modifier.weight(1f))
                if (p.telepon != null) {
                    TombolAksi("WhatsApp", Icons.Filled.Chat, { Aksi.whatsapp(context, p.telepon, "Halo ${p.nama}, terima kasih telah menghubungi PT Putra Wijaya Berjaya. ") }, Modifier.weight(1f), warna = PwbGreen)
                }
                IconButton(onClick = onHapus) { Icon(Icons.Filled.Delete, "Hapus", tint = PwbRed) }
            }
        }
    }
}

/* ============================ Persetujuan akun (pemilik) ============================ */

@Composable
fun AkunScreen() {
    val sesi = LocalSesi.current
    val scope = rememberCoroutineScope()
    val m = rememberMuat(sesi.versiData) { AdminApi.daftarAkun(it) }
    var tolak by remember { mutableStateOf<Akun?>(null) }

    fun jalankan(aksi: suspend () -> String) {
        scope.launch {
            try {
                sesi.info(aksi())
                sesi.dataBerubah()
            } catch (e: AdminApi.ApiException) {
                if (e.isUnauthorized) sesi.keluar(e.message) else sesi.info(e.message ?: "Gagal")
            }
        }
    }

    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar("Persetujuan Akun", "Hanya pemilik website", onKembali = sesi.tutup)
        IsiMuat(m) { d ->
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item { JudulBagian("Menunggu persetujuan (${d.menunggu.size})") }
                if (d.menunggu.isEmpty()) {
                    item { Kartu { Text("Tidak ada pendaftaran baru.", color = PwbTextSecondary) } }
                }
                items(d.menunggu, key = { "m${it.id}" }) { a ->
                    Kartu(Modifier.padding(bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Inisial(a.nama, 42.dp, latar = PwbAmberBg, warna = PwbAmber)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.nama, fontWeight = FontWeight.Bold, color = PwbText)
                                Text("Mendaftar ${a.waktu ?: ""}", fontSize = 12.5.sp, color = PwbTextSecondary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TombolAksi("Setujui", Icons.Filled.Check, { jalankan { AdminApi.setujuiAkun(sesi.token, a.id) } }, Modifier.weight(1f), warna = PwbGreen)
                            TombolAksi("Tolak", Icons.Filled.Close, { tolak = a }, Modifier.weight(1f), warna = PwbRed)
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)); JudulBagian("Akun aktif (${d.aktif.size})") }
                item {
                    Kartu(padding = 0.dp) {
                        d.aktif.forEachIndexed { i, a ->
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Inisial(a.nama, 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(a.nama, fontWeight = FontWeight.SemiBold, color = PwbText, modifier = Modifier.weight(1f))
                                if (a.pemilik) ChipStatus("Pemilik", "blue")
                            }
                            if (i < d.aktif.lastIndex) Pemisah(Modifier.padding(start = 66.dp))
                        }
                    }
                    Text(
                        "Untuk mencabut akses akun aktif, gunakan menu Persetujuan Akun di website.",
                        fontSize = 12.sp, color = PwbTextSecondary, modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }

    tolak?.let { a ->
        Konfirmasi("Tolak pendaftaran?", "Akun ${a.nama} akan dihapus.", "Tolak", bahaya = true,
            onBatal = { tolak = null },
            onYa = { tolak = null; jalankan { AdminApi.hapusAkun(sesi.token, a.id) } })
    }
}

/* ============================ Pengaturan notifikasi ============================ */

@Composable
fun PengaturanScreen(session: SessionStore) {
    val sesi = LocalSesi.current
    Column(Modifier.fillMaxSize().background(PwbBg)) {
        KepalaLayar("Pengaturan Notifikasi", "Notifikasi yang muncul di HP ini", onKembali = sesi.tutup)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Kartu(padding = 0.dp) {
                SaklarNotif(session, "status", Icons.Filled.LocalShipping, "Status pengiriman", "Masuk pabrik, berangkat, tiba, selesai")
                Pemisah()
                SaklarNotif(session, "gps", Icons.Filled.GpsOff, "Peringatan", "GPS supir mati & pengiriman terlambat")
                Pemisah()
                SaklarNotif(session, "pesan", Icons.Filled.Mail, "Pesan masuk", "Pesan dari formulir kontak website")
                if (sesi.admin.pemilik) {
                    Pemisah()
                    SaklarNotif(session, "akun", Icons.Filled.PersonAdd, "Akun admin baru", "Pendaftaran yang perlu disetujui")
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.NotificationsActive, null, tint = PwbNavy, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Notifikasi dicek tiap 15 menit saat aplikasi ditutup dan tiap 30 detik saat dibuka. " +
                        "Supaya tidak terlambat, izinkan PWB Admin berjalan di latar belakang di pengaturan baterai HP.",
                    fontSize = 12.5.sp, color = PwbTextSecondary
                )
            }
        }
    }
}

@Composable
private fun SaklarNotif(session: SessionStore, jenis: String, ikon: ImageVector, judul: String, ket: String) {
    var aktif by remember { mutableStateOf(session.notifAktif(jenis)) }
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        IkonBulat(ikon, PwbNavy, Color(0xFFE6EEFB), 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(judul, fontWeight = FontWeight.Bold, color = PwbText)
            Text(ket, fontSize = 12.5.sp, color = PwbTextSecondary)
        }
        Switch(
            checked = aktif,
            onCheckedChange = { aktif = it; session.aturNotif(jenis, it) },
            colors = SwitchDefaults.colors(checkedTrackColor = PwbNavy)
        )
    }
}
