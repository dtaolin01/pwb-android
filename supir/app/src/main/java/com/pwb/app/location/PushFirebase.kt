package com.pwb.app.location

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.pwb.app.data.PwbApi
import com.pwb.app.data.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Firebase Cloud Messaging untuk "membangunkan" HP seperti Life360.
 *
 * Nilai Firebase (project, app id, api key) TIDAK ditanam di aplikasi, tetapi dikirim website
 * di setiap jawaban API (pelacakan.fcm) setelah admin mengunggah berkas Firebase di menu
 * "Bangunkan HP Supir". Jadi Firebase bisa dipasang / diganti tanpa membangun ulang aplikasi.
 *
 * Alurnya: admin membuka Peta Armada → server mengirim pesan prioritas tinggi → [PwbFcmService]
 * → mode live aktif & layanan pelacakan langsung mengirim lokasi, walau aplikasi tertutup / HP tidur.
 */
object PushFirebase {

    private const val PREFS = "pwb_firebase"
    private const val KEY_OPSI = "opsi"
    private const val KEY_TERKIRIM = "terkirim"   // tanda token sudah terdaftar untuk sesi login ini

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Sesi login yang tokennya sudah diperiksa di proses ini (supaya tidak diperiksa tiap kiriman). */
    @Volatile
    private var dicekUntuk: String? = null

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Dipanggil saat aplikasi mulai ([com.pwb.app.AplikasiPwb]) — sebelum pesan Firebase diproses. */
    fun inisialisasi(context: Context): Boolean {
        if (FirebaseApp.getApps(context).isNotEmpty()) return true
        val o = prefs(context).getString(KEY_OPSI, null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return false
        return runCatching {
            FirebaseApp.initializeApp(
                context.applicationContext,
                FirebaseOptions.Builder()
                    .setProjectId(o.getString("project_id"))
                    .setGcmSenderId(o.getString("sender_id"))
                    .setApplicationId(o.getString("app_id"))
                    .setApiKey(o.getString("api_key"))
                    .build()
            )
            true
        }.getOrElse {
            android.util.Log.w("PWB", "Firebase gagal dinyalakan", it)
            false
        }
    }

    /** Terima nilai Firebase dari jawaban server (lihat [Konfigurasi.sinkron]). */
    fun sinkron(context: Context, opsi: JSONObject?) {
        if (opsi == null) return
        val p = prefs(context)
        val baru = opsi.toString()
        if (p.getString(KEY_OPSI, null) != baru) {
            // Project Firebase berganti → daftarkan ulang token (berlaku penuh setelah aplikasi dibuka ulang)
            p.edit().putString(KEY_OPSI, baru).remove(KEY_TERKIRIM).apply()
            dicekUntuk = null
        }
        if (inisialisasi(context)) daftarkan(context)
    }

    /** Pastikan token Firebase HP ini terdaftar di server untuk sesi login sekarang. */
    fun daftarkan(context: Context) {
        val sesi = SessionStore(context).token ?: return
        if (dicekUntuk == sesi) return
        dicekUntuk = sesi
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { kirimToken(context, it) }
                .addOnFailureListener { dicekUntuk = null }
        }.onFailure { dicekUntuk = null }
    }

    /** Kirim token ke server bila belum pernah untuk sesi login ini (atau token berganti). */
    fun kirimToken(context: Context, fcm: String) {
        val sesi = SessionStore(context).token ?: return
        val tanda = (sesi + "|" + fcm).hashCode().toString()
        if (prefs(context).getString(KEY_TERKIRIM, null) == tanda) return
        scope.launch {
            runCatching { PwbApi.daftarFcm(sesi, fcm) }
                .onSuccess { prefs(context).edit().putString(KEY_TERKIRIM, tanda).apply() }
                .onFailure { dicekUntuk = null }   // coba lagi di kiriman berikutnya
        }
    }

}
