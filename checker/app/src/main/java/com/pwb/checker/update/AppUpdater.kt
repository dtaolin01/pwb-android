package com.pwb.checker.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Pembaruan otomatis dari website (tanpa Play Store).
 *
 * 1. Saat aplikasi dibuka, cek GET /api/aplikasi/{APLIKASI}/versi
 * 2. Kalau version code di server lebih besar → tampilkan dialog
 * 3. Unduh APK (dengan progress), cek SHA-256, lalu buka layar "Pasang" Android
 *
 * APK baru diunggah admin di dashboard website: menu "Update Aplikasi".
 */
object AppUpdater {

    // TODO: "supir" untuk aplikasi supir, "checker" untuk aplikasi checker
    const val APLIKASI = "checker"

    // TODO: ganti kalau domain berbeda. Wajib https.
    private const val SITE = "https://putrawijayaberjaya.com"

    data class Info(
        val versionCode: Long,
        val versionName: String,
        val catatan: String?,
        val wajib: Boolean,
        val ukuran: Long,
        val sha256: String,
        val url: String
    ) {
        val ukuranLabel: String get() = String.format("%.1f MB", ukuran / 1048576.0)
    }

    fun versionCodeTerpasang(context: Context): Long =
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))

    fun versionNameTerpasang(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "-"

    /** Versi baru kalau ada, null kalau sudah terbaru / gagal cek (tidak mengganggu pemakaian). */
    suspend fun cek(context: Context): Info? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL("$SITE/api/aplikasi/$APLIKASI/versi").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
            }
            val json = try {
                if (conn.responseCode !in 200..299) return@withContext null
                JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            } finally {
                conn.disconnect()
            }
            if (!json.optBoolean("ada")) return@withContext null

            val info = Info(
                versionCode = json.getLong("version_code"),
                versionName = json.optString("version_name"),
                catatan = if (json.isNull("catatan")) null else json.optString("catatan").ifBlank { null },
                wajib = json.optBoolean("wajib"),
                ukuran = json.optLong("ukuran"),
                sha256 = json.optString("sha256"),
                url = json.getString("url")
            )
            if (info.versionCode > versionCodeTerpasang(context)) info else null
        } catch (e: Exception) {
            null
        }
    }

    /** Unduh APK ke cache aplikasi + verifikasi SHA-256. */
    suspend fun unduh(context: Context, info: Info, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "pwb-$APLIKASI-${info.versionCode}.apk")
        dir.listFiles()?.filter { it != file }?.forEach { it.delete() }   // hapus unduhan lama

        if (file.exists() && sha256(file) == info.sha256) {
            onProgress(1f)
            return@withContext file
        }

        val conn = (URL(info.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
        }
        try {
            if (conn.responseCode !in 200..299) throw IOException("Gagal mengunduh (${conn.responseCode}).")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.ukuran
            val digest = MessageDigest.getInstance("SHA-256")
            var dibaca = 0L
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        dibaca += n
                        if (total > 0) onProgress((dibaca.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            val hasil = digest.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256.isNotBlank() && hasil != info.sha256) {
                file.delete()
                throw IOException("File unduhan rusak, silakan coba lagi.")
            }
        } catch (e: IOException) {
            file.delete()
            throw IOException(e.message ?: "Gagal mengunduh. Periksa koneksi internet.")
        } finally {
            conn.disconnect()
        }
        file
    }

    /** Android 8+: aplikasi perlu izin "Pasang aplikasi tidak dikenal". */
    fun bolehMemasang(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun bukaPengaturanIzin(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Buka layar "Pasang" bawaan Android. */
    fun pasang(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

private enum class Tahap { TAWARKAN, MENGUNDUH, PERLU_IZIN, SIAP_PASANG, GAGAL }

/** Cek ulang paling sering tiap 30 menit (saat aplikasi dibuka / kembali ke depan). */
private const val JEDA_CEK_MS = 30 * 60 * 1000L

/**
 * Bungkus seluruh aplikasi dengan ini:  UpdateGate { AplikasiAnda() }
 * Dialog pembaruan muncul otomatis di atas layar mana pun (login maupun beranda).
 */
@Composable
fun UpdateGate(content: @Composable () -> Unit) {
    // Versi Google Play: update lewat Play Store, bukan dari website
    if (!com.pwb.checker.BuildConfig.UPDATE_SENDIRI) {
        content()
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var info by remember { mutableStateOf<AppUpdater.Info?>(null) }
    var nanti by rememberSaveable { mutableStateOf(false) }      // "Nanti" berlaku sampai aplikasi ditutup
    var tahap by remember { mutableStateOf(Tahap.TAWARKAN) }
    var progress by remember { mutableFloatStateOf(0f) }
    var pesanGagal by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    val terakhirCek = remember { longArrayOf(0L) }

    fun mulaiUnduh(i: AppUpdater.Info) {
        tahap = Tahap.MENGUNDUH
        progress = 0f
        scope.launch {
            try {
                val f = AppUpdater.unduh(context, i) { progress = it }
                file = f
                if (AppUpdater.bolehMemasang(context)) {
                    tahap = Tahap.SIAP_PASANG
                    AppUpdater.pasang(context, f)
                } else {
                    tahap = Tahap.PERLU_IZIN
                }
            } catch (e: Exception) {
                pesanGagal = e.message ?: "Gagal mengunduh pembaruan."
                tahap = Tahap.GAGAL
            }
        }
    }

    LaunchedEffect(Unit) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Kembali dari pengaturan izin → langsung buka layar Pasang
            val f = file
            if (tahap == Tahap.PERLU_IZIN && f != null && AppUpdater.bolehMemasang(context)) {
                tahap = Tahap.SIAP_PASANG
                AppUpdater.pasang(context, f)
            }
            if (tahap == Tahap.TAWARKAN && System.currentTimeMillis() - terakhirCek[0] > JEDA_CEK_MS) {
                terakhirCek[0] = System.currentTimeMillis()
                info = AppUpdater.cek(context)
            }
        }
    }

    content()

    val i = info ?: return
    if (nanti && !i.wajib) return

    AlertDialog(
        onDismissRequest = { if (!i.wajib && tahap != Tahap.MENGUNDUH) nanti = true },
        properties = DialogProperties(dismissOnBackPress = !i.wajib, dismissOnClickOutside = false),
        title = { Text(if (i.wajib) "Pembaruan wajib" else "Versi baru tersedia", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Versi ${i.versionName} (${i.ukuranLabel}). Versi Anda: ${AppUpdater.versionNameTerpasang(context)}.")
                i.catatan?.let {
                    Spacer(Modifier.height(10.dp))
                    Text("Apa yang baru:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(it, fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                when (tahap) {
                    Tahap.MENGUNDUH -> {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("Mengunduh ${(progress * 100).toInt()}%…", fontSize = 13.sp)
                    }
                    Tahap.PERLU_IZIN -> Text(
                        "Satu langkah lagi: izinkan aplikasi ini memasang pembaruan. " +
                            "Aktifkan \"Izinkan dari sumber ini\", lalu tekan tombol kembali.",
                        fontSize = 13.sp
                    )
                    Tahap.SIAP_PASANG -> Text("Unduhan selesai. Tekan \"Pasang\" di layar berikutnya.", fontSize = 13.sp)
                    Tahap.GAGAL -> Text(pesanGagal ?: "Gagal mengunduh pembaruan.", fontSize = 13.sp)
                    Tahap.TAWARKAN -> if (i.wajib) Text("Versi ini wajib dipasang untuk melanjutkan.", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            when (tahap) {
                Tahap.TAWARKAN -> TextButton(onClick = { mulaiUnduh(i) }) { Text("Perbarui sekarang", fontWeight = FontWeight.Bold) }
                Tahap.GAGAL -> TextButton(onClick = { mulaiUnduh(i) }) { Text("Coba lagi", fontWeight = FontWeight.Bold) }
                Tahap.PERLU_IZIN -> TextButton(onClick = { AppUpdater.bukaPengaturanIzin(context) }) { Text("Buka pengaturan", fontWeight = FontWeight.Bold) }
                Tahap.SIAP_PASANG -> TextButton(onClick = { file?.let { AppUpdater.pasang(context, it) } }) { Text("Pasang", fontWeight = FontWeight.Bold) }
                Tahap.MENGUNDUH -> {}
            }
        },
        dismissButton = {
            if (!i.wajib && tahap != Tahap.MENGUNDUH) {
                TextButton(onClick = { nanti = true }) { Text("Nanti") }
            }
        }
    )
}
