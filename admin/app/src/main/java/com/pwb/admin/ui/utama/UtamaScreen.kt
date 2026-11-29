package com.pwb.admin.ui.utama

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pwb.admin.data.Admin
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.SessionStore
import com.pwb.admin.notif.NotifScheduler
import com.pwb.admin.notif.Notifier
import com.pwb.admin.ui.armada.ArmadaScreen
import com.pwb.admin.ui.beranda.BerandaScreen
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.komponen.LocalSesi
import com.pwb.admin.ui.komponen.Sesi
import com.pwb.admin.ui.lainnya.AkunScreen
import com.pwb.admin.ui.lainnya.LainnyaScreen
import com.pwb.admin.ui.lainnya.NotifikasiScreen
import com.pwb.admin.ui.lainnya.PengaturanScreen
import com.pwb.admin.ui.lainnya.PesanScreen
import com.pwb.admin.ui.master.FormChecker
import com.pwb.admin.ui.master.FormPelanggan
import com.pwb.admin.ui.master.FormSupir
import com.pwb.admin.ui.master.FormTruk
import com.pwb.admin.ui.master.MasterScreen
import com.pwb.admin.ui.pengiriman.DetailPengirimanScreen
import com.pwb.admin.ui.pengiriman.FormPengirimanScreen
import com.pwb.admin.ui.pengiriman.PengirimanScreen
import com.pwb.admin.ui.theme.PwbBg
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbRed
import com.pwb.admin.ui.theme.PwbSky
import com.pwb.admin.ui.theme.PwbTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab(val judul: String, val ikon: ImageVector) {
    Beranda("Beranda", Icons.Filled.Dashboard),
    Armada("Armada", Icons.Filled.Map),
    Pengiriman("Pengiriman", Icons.Filled.Inventory2),
    Data("Data", Icons.Filled.Storage),
    Lainnya("Lainnya", Icons.Filled.Menu),
}

/** Notifikasi & lencana dicek tiap 30 detik selama aplikasi terbuka. */
private const val CEK_MS = 30_000L

@Composable
fun UtamaScreen(
    token: String,
    admin: Admin,
    session: SessionStore,
    dariNotif: Layar?,
    sudahDibuka: () -> Unit,
    onAdminBerubah: (Admin) -> Unit,
    onKeluar: (pesan: String?, keServer: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var tab by remember { mutableStateOf(Tab.Beranda) }
    val tumpukan = remember { mutableStateListOf<Layar>() }
    var versiData by remember { mutableStateOf(0) }
    var lencanaLainnya by remember { mutableStateOf(0) }

    val sesi = Sesi(
        token = token,
        admin = admin,
        keluar = { pesan -> onKeluar(pesan, false) },
        buka = { tumpukan.add(it) },
        tutup = { if (tumpukan.isNotEmpty()) tumpukan.removeAt(tumpukan.lastIndex) },
        info = { pesan -> scope.launch { snackbar.showSnackbar(pesan) } },
        versiData = versiData,
        dataBerubah = { versiData++ },
    )

    // Dibuka dari notifikasi HP → langsung ke layar terkait
    LaunchedEffect(dariNotif) {
        if (dariNotif != null) {
            tumpukan.add(dariNotif)
            sudahDibuka()
        }
    }

    // Izin notifikasi (Android 13+) & pengecekan latar belakang tiap 15 menit
    val izinNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) izinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        NotifScheduler.start(context)
    }

    // Selama terbuka: notifikasi baru langsung muncul + lencana menu "Lainnya"
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(token) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    if (Notifier.cekDanTampilkan(context, token, session) > 0) versiData++
                    val r = AdminApi.ringkasan(token)
                    lencanaLainnya = r.angka.pesanBaru + r.angka.akunMenunggu
                    if (r.admin.nama.isNotBlank() && r.admin != admin) onAdminBerubah(r.admin)
                } catch (e: AdminApi.ApiException) {
                    if (e.isUnauthorized) onKeluar(e.message, false)
                }
                delay(CEK_MS)
            }
        }
    }

    BackHandler(enabled = tumpukan.isNotEmpty() || tab != Tab.Beranda) {
        if (tumpukan.isNotEmpty()) tumpukan.removeAt(tumpukan.lastIndex) else tab = Tab.Beranda
    }

    CompositionLocalProvider(LocalSesi provides sesi) {
        Box(Modifier.fillMaxSize().background(PwbBg)) {
            val atas = tumpukan.lastOrNull()
            if (atas == null) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (tab) {
                            Tab.Beranda -> BerandaScreen(onKeTab = { tab = it })
                            Tab.Armada -> ArmadaScreen()
                            Tab.Pengiriman -> PengirimanScreen()
                            Tab.Data -> MasterScreen()
                            Tab.Lainnya -> LainnyaScreen(onKeluar = { onKeluar(null, true) })
                        }
                    }
                    NavBawah(tab, lencanaLainnya) { tab = it }
                }
            } else {
                when (atas) {
                    is Layar.Detail -> DetailPengirimanScreen(atas.id)
                    is Layar.FormPengiriman -> FormPengirimanScreen(atas.id)
                    is Layar.FormTruk -> FormTruk(atas.truk)
                    is Layar.FormSupir -> FormSupir(atas.supir)
                    is Layar.FormPelanggan -> FormPelanggan(atas.pelanggan)
                    is Layar.FormChecker -> FormChecker(atas.checker)
                    Layar.Notifikasi -> NotifikasiScreen()
                    Layar.PesanMasuk -> PesanScreen()
                    Layar.AkunAdmin -> AkunScreen()
                    Layar.Pengaturan -> PengaturanScreen(session)
                }
            }

            SnackbarHost(
                snackbar,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp)
            ) { data ->
                Snackbar(snackbarData = data, containerColor = PwbNavy, contentColor = Color.White)
            }
        }
    }
}

@Composable
private fun NavBawah(aktif: Tab, lencanaLainnya: Int, onPilih: (Tab) -> Unit) {
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
        Tab.values().forEach { t ->
            NavigationBarItem(
                selected = t == aktif,
                onClick = { onPilih(t) },
                icon = {
                    if (t == Tab.Lainnya && lencanaLainnya > 0) {
                        BadgedBox(badge = { Badge(containerColor = PwbRed) { Text(lencanaLainnya.toString()) } }) {
                            Icon(t.ikon, t.judul)
                        }
                    } else {
                        Icon(t.ikon, t.judul)
                    }
                },
                label = { Text(t.judul, fontSize = 11.5.sp, fontWeight = if (t == aktif) FontWeight.Bold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = PwbNavy,
                    selectedTextColor = PwbNavy,
                    indicatorColor = PwbSky,
                    unselectedIconColor = PwbTextSecondary,
                    unselectedTextColor = PwbTextSecondary,
                ),
            )
        }
    }
}
