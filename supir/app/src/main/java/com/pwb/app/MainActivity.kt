package com.pwb.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pwb.app.data.FotoBukti
import com.pwb.app.data.PwbApi
import com.pwb.app.data.SessionStore
import com.pwb.app.location.Kesiapan
import com.pwb.app.location.Konfigurasi
import com.pwb.app.location.LocationScheduler
import com.pwb.app.location.LocationService
import com.pwb.app.location.LocationWorker
import com.pwb.app.ui.cek.CekPelacakanScreen
import com.pwb.app.ui.home.HomeScreen
import com.pwb.app.ui.login.LoginScreen
import com.pwb.app.ui.theme.PwbNavy
import com.pwb.app.update.UpdateGate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Status bar transparan dengan ikon putih (seperti desain)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT, PwbNavy.toArgb()
            )
        )
        setContent {
            MaterialTheme {
                // Cek versi baru di website saat dibuka → unduh & pasang otomatis
                UpdateGate { PwbApp() }
            }
        }
    }
}

/** Data pesanan dimuat ulang otomatis tiap 1 menit selama aplikasi terbuka. */
private const val REFRESH_INTERVAL_MS = 60_000L

@Composable
private fun PwbApp() {
    val context = LocalContext.current
    val session = remember { SessionStore(context) }
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf(session.token) }
    var namaSupir by remember { mutableStateOf(session.namaSupir) }

    var loginLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    var pesanan by remember { mutableStateOf<PwbApi.Pesanan?>(null) }
    var loading by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var mengirimFoto by remember { mutableStateOf(false) }
    var fotoError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var locationWarning by remember { mutableStateOf<String?>(null) }
    var bukaCek by remember { mutableStateOf(false) }
    var pelacakanBermasalah by remember { mutableStateOf(!Kesiapan.semuaOk(context)) }

    fun logoutLocal(message: String? = null) {
        session.clear()
        LocationScheduler.stop(context)
        token = null
        pesanan = null
        error = null
        loginError = message
    }

    suspend fun refresh() {
        val t = token ?: return
        loading = true
        try {
            val p = PwbApi.pesanan(t)
            pesanan = p
            error = null
            Konfigurasi.sinkron(context)   // pengaturan pelacakan terbaru dari website
            // Pelacakan selalu aktif selama login (seperti Life360); nyalakan lagi kalau sempat mati
            if (!LocationService.running) LocationService.start(context)
        } catch (e: PwbApi.ApiException) {
            if (e.isUnauthorized) logoutLocal(e.message) else error = e.message
        } finally {
            loading = false
        }
    }

    val currentToken = token
    if (currentToken == null) {
        // ===== Halaman 1: Login =====
        LoginScreen(
            isLoading = loginLoading,
            error = loginError,
            onLogin = { telepon, plat ->
                scope.launch {
                    loginLoading = true
                    loginError = null
                    try {
                        val result = PwbApi.login(telepon, plat)
                        session.save(result)
                        namaSupir = result.namaSupir
                        token = result.token
                    } catch (e: PwbApi.ApiException) {
                        loginError = e.message
                    } finally {
                        loginLoading = false
                    }
                }
            }
        )
    } else {
        // ===== Halaman 2: Data Perjalanan =====
        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(currentToken) {
            // Muat data saat aplikasi dibuka & tiap 1 menit selama tampil di layar
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    pelacakanBermasalah = !Kesiapan.semuaOk(context)
                    refresh()
                    delay(REFRESH_INTERVAL_MS)
                }
            }
        }

        LocationPermissionGate(
            onReady = {
                locationWarning = null
                LocationScheduler.start(context)    // pelacakan terus-menerus + penjaga tiap 15 menit
                LocationScheduler.sendNow(context)  // + langsung kirim sekarang
            },
            onDenied = {
                locationWarning = "Izin lokasi ditolak. Posisi truk tidak dapat dikirim ke kantor. " +
                    "Aktifkan di Pengaturan > Aplikasi > PWB > Izin > Lokasi."
            }
        )

        if (bukaCek) {
            CekPelacakanScreen(onTutup = {
                bukaCek = false
                pelacakanBermasalah = !Kesiapan.semuaOk(context)
            })
            return
        }

        HomeScreen(
            pelacakanBermasalah = pelacakanBermasalah,
            onNotificationClick = { bukaCek = true },
            pesanan = pesanan,
            namaSupir = namaSupir,
            isLoading = loading,
            isFinishing = finishing,
            error = error ?: locationWarning,
            onRefresh = { scope.launch { refresh() } },
            onFinishOrder = { p ->
                scope.launch {
                    finishing = true
                    try {
                        PwbApi.selesaikan(currentToken, p.id)
                        refresh()
                    } catch (e: PwbApi.ApiException) {
                        if (e.isUnauthorized) logoutLocal(e.message) else error = e.message
                    } finally {
                        finishing = false
                    }
                }
            },
            mengirimFoto = mengirimFoto,
            fotoError = fotoError,
            onKirimFoto = { uri, dariKamera ->
                val p = pesanan
                if (p != null) scope.launch {
                    mengirimFoto = true
                    fotoError = null
                    try {
                        val foto = FotoBukti.siapkan(context, uri, dariKamera)
                        val daftar = PwbApi.kirimFoto(currentToken, p.id, foto)
                        pesanan = pesanan?.copy(fotoBukti = daftar)
                    } catch (e: PwbApi.ApiException) {
                        if (e.isUnauthorized) logoutLocal(e.message) else fotoError = e.message
                    } catch (e: Exception) {
                        fotoError = "Foto tidak bisa diproses, coba ambil ulang."
                    } finally {
                        mengirimFoto = false
                    }
                }
            },
            onHapusFoto = { f ->
                val p = pesanan
                if (p != null) scope.launch {
                    try {
                        pesanan = pesanan?.copy(fotoBukti = PwbApi.hapusFoto(currentToken, p.id, f.id))
                    } catch (e: PwbApi.ApiException) {
                        if (e.isUnauthorized) logoutLocal(e.message) else fotoError = e.message
                    }
                }
            },
            onLogout = {
                scope.launch {
                    PwbApi.logout(currentToken)
                    logoutLocal()
                }
            }
        )
    }
}

/**
 * Minta izin supaya pelacakan bisa jalan terus walau aplikasi ditutup (seperti Life360):
 * 1. Lokasi saat aplikasi dipakai (wajib).
 * 2. "Izinkan sepanjang waktu" (Android 10+).
 * 3. Bebas dari pengoptimalan baterai (supaya HP tidak mematikan pelacakan).
 * 4. Sekali saja: petunjuk izin "Mulai otomatis" untuk HP Vivo/Oppo/Xiaomi/dll.
 */
@Composable
private fun LocationPermissionGate(onReady: () -> Unit, onDenied: () -> Unit) {
    val context = LocalContext.current
    var showBackgroundDialog by remember { mutableStateOf(false) }
    var showBateraiDialog by remember { mutableStateOf(false) }
    var showAutostartDialog by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("pwb_izin", Context.MODE_PRIVATE) }

    fun cekAutostart() {
        if (!prefs.getBoolean("tips_autostart", false)) showAutostartDialog = true
    }

    val bateraiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { cekAutostart() }

    fun cekBaterai() {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
            showBateraiDialog = true
        } else {
            cekAutostart()
        }
    }

    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        LocationService.start(context)
        cekBaterai()
    }

    // Android 13+: izin notifikasi agar notifikasi "Pengiriman berlangsung" terlihat
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    fun mintaIzinNotif() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val foregroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            mintaIzinNotif()
            onReady()
            if (needsBackgroundPermission(context)) showBackgroundDialog = true else cekBaterai()
        } else {
            onDenied()
        }
    }

    LaunchedEffect(Unit) {
        if (LocationWorker.hasLocationPermission(context)) {
            onReady()
            mintaIzinNotif()
            if (needsBackgroundPermission(context)) showBackgroundDialog = true else cekBaterai()
        } else {
            foregroundLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    if (showBackgroundDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        AlertDialog(
            onDismissRequest = { showBackgroundDialog = false },
            title = { Text("Izinkan lokasi sepanjang waktu") },
            text = {
                Text(
                    "Posisi truk dikirim terus ke kantor, termasuk saat aplikasi ditutup dan layar mati. " +
                        "Pada layar berikutnya pilih \"Izinkan sepanjang waktu\"."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showBackgroundDialog = false
                    backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }) { Text("Lanjutkan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundDialog = false; cekBaterai() }) { Text("Nanti") }
            }
        )
    }

    if (showBateraiDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        AlertDialog(
            onDismissRequest = { showBateraiDialog = false; cekAutostart() },
            title = { Text("Jangan batasi baterai") },
            text = {
                Text(
                    "Supaya HP tidak mematikan pelacakan lokasi, izinkan PWB Supir berjalan tanpa " +
                        "pembatasan baterai. Pada layar berikutnya pilih \"Izinkan\"."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showBateraiDialog = false
                    val minta = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName))
                    runCatching { bateraiLauncher.launch(minta) }.onFailure {
                        runCatching { bateraiLauncher.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                            .onFailure { cekAutostart() }
                    }
                }) { Text("Lanjutkan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showBateraiDialog = false; cekAutostart() }) { Text("Nanti") }
            }
        )
    }

    if (showAutostartDialog) {
        val selesai = {
            showAutostartDialog = false
            prefs.edit().putBoolean("tips_autostart", true).apply()
        }
        AlertDialog(
            onDismissRequest = { selesai() },
            title = { Text("Satu langkah lagi") },
            text = {
                Text(
                    "Di HP Vivo, Oppo, Xiaomi, Realme, dan sejenisnya, buka Pengaturan aplikasi PWB Supir lalu:\n\n" +
                        "• aktifkan \"Mulai otomatis\" / \"Autostart\"\n" +
                        "• Baterai: pilih \"Tidak dibatasi\" / \"Izinkan aktivitas latar belakang\"\n\n" +
                        "Jangan tutup paksa aplikasi ini. Notifikasi \"Pelacakan aktif\" harus selalu ada."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    selesai()
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }) { Text("Buka Pengaturan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { selesai() }) { Text("Sudah") }
            }
        )
    }
}

private fun needsBackgroundPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) !=
        PackageManager.PERMISSION_GRANTED
