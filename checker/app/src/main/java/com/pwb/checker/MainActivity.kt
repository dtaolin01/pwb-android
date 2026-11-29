package com.pwb.checker

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pwb.checker.data.CheckerApi
import com.pwb.checker.data.SessionStore
import com.pwb.checker.notif.NotifScheduler
import com.pwb.checker.notif.Notifier
import com.pwb.checker.ui.home.HomeScreen
import com.pwb.checker.ui.login.LoginScreen
import com.pwb.checker.ui.theme.PwbNavy
import com.pwb.checker.update.UpdateGate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, PwbNavy.toArgb())
        )
        Notifier.buatChannel(this)
        setContent {
            MaterialTheme {
                // Cek versi baru di website saat dibuka → unduh & pasang otomatis
                UpdateGate { CheckerApp() }
            }
        }
    }
}

/** Daftar truk & notifikasi baru dicek tiap 30 detik selama aplikasi terbuka. */
private const val REFRESH_INTERVAL_MS = 30_000L

@Composable
private fun CheckerApp() {
    val context = LocalContext.current
    val session = remember { SessionStore(context) }
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf(session.token) }
    var nama by remember { mutableStateOf(session.nama) }

    var loginLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    var daftar by remember { mutableStateOf<CheckerApi.DaftarTruk?>(null) }
    var notifikasi by remember { mutableStateOf<List<CheckerApi.Notifikasi>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun logoutLocal(message: String? = null) {
        session.clear()
        NotifScheduler.stop(context)
        token = null
        daftar = null
        notifikasi = emptyList()
        error = null
        loginError = message
    }

    suspend fun refresh() {
        val t = token ?: return
        loading = true
        try {
            daftar = CheckerApi.truk(t)
            // Notifikasi baru juga dimunculkan di HP walau aplikasi sedang dibuka
            if (Notifier.cekDanTampilkan(context, t, session) > 0) {
                notifikasi = CheckerApi.notifikasi(t).data
            }
            error = null
        } catch (e: CheckerApi.ApiException) {
            if (e.isUnauthorized) logoutLocal(e.message) else error = e.message
        } finally {
            loading = false
        }
    }

    suspend fun muatNotifikasi() {
        val t = token ?: return
        try {
            notifikasi = CheckerApi.notifikasi(t).data
        } catch (e: CheckerApi.ApiException) {
            if (e.isUnauthorized) logoutLocal(e.message) else error = e.message
        }
    }

    val currentToken = token
    if (currentToken == null) {
        LoginScreen(
            isLoading = loginLoading,
            error = loginError,
            onLogin = { telepon, pin ->
                scope.launch {
                    loginLoading = true
                    loginError = null
                    try {
                        val result = CheckerApi.login(telepon, pin)
                        session.save(result)
                        nama = result.nama
                        token = result.token
                    } catch (e: CheckerApi.ApiException) {
                        loginError = e.message
                    } finally {
                        loginLoading = false
                    }
                }
            }
        )
    } else {
        // Izin notifikasi (Android 13+)
        val izinNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) izinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            NotifScheduler.start(context)     // cek notifikasi tiap 15 menit di latar belakang
            muatNotifikasi()
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(currentToken) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    refresh()
                    delay(REFRESH_INTERVAL_MS)
                }
            }
        }

        HomeScreen(
            namaChecker = nama,
            daftar = daftar,
            notifikasi = notifikasi,
            isLoading = loading,
            error = error,
            onRefresh = { scope.launch { refresh(); muatNotifikasi() } },
            onOpenNotifikasi = { scope.launch { muatNotifikasi() } },
            onLogout = {
                scope.launch {
                    CheckerApi.logout(currentToken)
                    logoutLocal()
                }
            }
        )
    }
}
