package com.pwb.admin.ui.komponen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.pwb.admin.data.Admin
import com.pwb.admin.data.AdminApi
import com.pwb.admin.data.Pelanggan
import com.pwb.admin.data.Checker
import com.pwb.admin.data.Supir
import com.pwb.admin.data.Truk

/* =====================================================================
 * Navigasi sederhana: layar yang dibuka di atas tab utama (bisa ditumpuk,
 * tombol Kembali menutup yang paling atas).
 * ===================================================================== */
sealed class Layar {
    data class Detail(val id: Int) : Layar()
    data class FormPengiriman(val id: Int? = null) : Layar()
    data class FormTruk(val truk: Truk? = null) : Layar()
    data class FormSupir(val supir: Supir? = null) : Layar()
    data class FormPelanggan(val pelanggan: Pelanggan? = null) : Layar()
    data class FormChecker(val checker: Checker? = null) : Layar()
    object Notifikasi : Layar()
    object PesanMasuk : Layar()
    object AkunAdmin : Layar()
    object Pengaturan : Layar()
}

/** Semua yang dibutuhkan layar: token, profil admin, navigasi, pesan singkat. */
class Sesi(
    val token: String,
    val admin: Admin,
    val keluar: (String?) -> Unit,
    val buka: (Layar) -> Unit,
    val tutup: () -> Unit,
    val info: (String) -> Unit,
    /** Naik setiap ada perubahan data (simpan/hapus) → daftar di layar lain ikut memuat ulang. */
    val versiData: Int,
    val dataBerubah: () -> Unit,
)

val LocalSesi = staticCompositionLocalOf<Sesi> { error("Sesi belum disediakan") }

/* =====================================================================
 * Memuat data dari server dengan status memuat / gagal.
 * ===================================================================== */
class Muat<T> {
    var data by mutableStateOf<T?>(null)
    var memuat by mutableStateOf(false)
    var gagal by mutableStateOf<String?>(null)
    var versi by mutableStateOf(0)
    fun ulang() { versi++ }
}

/**
 * Contoh: `val m = rememberMuat(sesi.versiData) { token -> AdminApi.ringkasan(token) }`
 * Data dimuat saat layar tampil, saat `kunci` berubah, dan saat `m.ulang()` dipanggil.
 */
@Composable
fun <T> rememberMuat(vararg kunci: Any?, ambil: suspend (String) -> T): Muat<T> {
    val sesi = LocalSesi.current
    val m = remember { Muat<T>() }
    LaunchedEffect(m.versi, *kunci) {
        m.memuat = true
        try {
            m.data = ambil(sesi.token)
            m.gagal = null
        } catch (e: AdminApi.ApiException) {
            if (e.isUnauthorized) sesi.keluar(e.message) else m.gagal = e.message
        } finally {
            m.memuat = false
        }
    }
    return m
}

/* =====================================================================
 * Aksi ke aplikasi lain: telepon, WhatsApp, bagikan, buka link.
 * ===================================================================== */
object Aksi {
    fun telepon(context: Context, nomor: String?) {
        if (nomor.isNullOrBlank()) return toast(context, "Nomor telepon belum diisi")
        mulai(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + nomor.filter { it.isDigit() || it == '+' })))
    }

    fun whatsapp(context: Context, nomor: String?, teks: String = "") {
        val n = nomorWa(nomor) ?: return toast(context, "Nomor WhatsApp belum diisi")
        mulai(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=" + Uri.encode(teks))))
    }

    fun email(context: Context, alamat: String?, subjek: String = "") {
        if (alamat.isNullOrBlank()) return toast(context, "Email belum diisi")
        mulai(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$alamat?subject=" + Uri.encode(subjek))))
    }

    fun bagikan(context: Context, teks: String, judul: String = "Bagikan") {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, teks)
        mulai(context, Intent.createChooser(i, judul))
    }

    fun bukaLink(context: Context, url: String) {
        if (url.isBlank()) return
        mulai(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun peta(context: Context, lat: Double, lng: Double, label: String) {
        mulai(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(" + Uri.encode(label) + ")")))
    }

    /** "0812-3456 789" → "628123456789" */
    fun nomorWa(nomor: String?): String? {
        var n = nomor?.filter { it.isDigit() } ?: return null
        if (n.startsWith("0")) n = "62" + n.drop(1) else if (n.startsWith("8")) n = "62$n"
        return n.takeIf { it.length >= 10 }
    }

    private fun mulai(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            toast(context, "Tidak ada aplikasi yang bisa membuka ini")
        }
    }

    private fun toast(context: Context, pesan: String) = Toast.makeText(context, pesan, Toast.LENGTH_SHORT).show()
}
