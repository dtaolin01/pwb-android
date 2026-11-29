package com.pwb.admin

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.SessionStore
import com.pwb.admin.notif.NotifScheduler
import com.pwb.admin.notif.Notifier
import com.pwb.admin.ui.komponen.Layar
import com.pwb.admin.ui.login.LoginScreen
import com.pwb.admin.ui.theme.PwbNavy
import com.pwb.admin.ui.theme.PwbTema
import com.pwb.admin.ui.utama.UtamaScreen
import com.pwb.admin.update.UpdateGate
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Layar yang dibuka dari notifikasi (mis. detail pengiriman). */
    private var dariNotif by mutableStateOf<Layar?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, PwbNavy.toArgb())
        )
        Notifier.buatChannel(this)
        dariNotif = layarDari(intent)
        setContent {
            PwbTema {
                // Cek versi baru di website saat dibuka → unduh & pasang otomatis
                UpdateGate {
                    AdminApp(dariNotif = dariNotif, sudahDibuka = { dariNotif = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        layarDari(intent)?.let { dariNotif = it }
    }

    private fun layarDari(intent: Intent?): Layar? {
        val id = intent?.getIntExtra(Notifier.EXTRA_PENGIRIMAN_ID, 0) ?: 0
        if (id > 0) return Layar.Detail(id)
        return when (intent?.getStringExtra(Notifier.EXTRA_BUKA)) {
            "pesan" -> Layar.PesanMasuk
            "akun" -> Layar.AkunAdmin
            "notifikasi" -> Layar.Notifikasi
            else -> null
        }
    }
}

@Composable
private fun AdminApp(dariNotif: Layar?, sudahDibuka: () -> Unit) {
    val context = LocalContext.current
    val session = remember { SessionStore(context) }
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf(session.token) }
    var admin by remember { mutableStateOf(session.admin) }
    var loginMemuat by remember { mutableStateOf(false) }
    var loginGagal by remember { mutableStateOf<String?>(null) }

    fun keluarLokal(pesan: String? = null) {
        session.hapus()
        NotifScheduler.stop(context)
        token = null
        admin = null
        loginGagal = pesan
    }

    val t = token
    val a = admin
    if (t == null || a == null) {
        LoginScreen(
            isLoading = loginMemuat,
            error = loginGagal,
            onLogin = { identifier, password ->
                scope.launch {
                    loginMemuat = true
                    loginGagal = null
                    try {
                        val hasil = AdminApi.login(identifier, password, "${Build.MANUFACTURER} ${Build.MODEL}")
                        session.simpan(hasil)
                        admin = hasil.admin
                        token = hasil.token
                    } catch (e: AdminApi.ApiException) {
                        loginGagal = e.message
                    } finally {
                        loginMemuat = false
                    }
                }
            }
        )
    } else {
        UtamaScreen(
            token = t,
            admin = a,
            session = session,
            dariNotif = dariNotif,
            sudahDibuka = sudahDibuka,
            onAdminBerubah = { admin = it; session.perbaruiAdmin(it) },
            onKeluar = { pesan, keServer ->
                scope.launch {
                    if (keServer) AdminApi.logout(t)
                    keluarLokal(pesan)
                }
            },
        )
    }
}
