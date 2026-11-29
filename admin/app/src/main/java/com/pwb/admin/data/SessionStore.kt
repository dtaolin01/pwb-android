package com.pwb.admin.data

import android.content.Context

/** Token login admin + ID notifikasi terakhir yang sudah ditampilkan di HP. */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("pwb_admin", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString(KEY_TOKEN, null)

    val admin: Admin?
        get() {
            val nama = prefs.getString(KEY_NAMA, null) ?: return null
            return Admin(prefs.getInt(KEY_ID, 0), nama, prefs.getBoolean(KEY_PEMILIK, false))
        }

    var notifikasiTerakhirId: Long
        get() = prefs.getLong(KEY_NOTIF, 0)
        set(value) = prefs.edit().putLong(KEY_NOTIF, value).apply()

    /** Notifikasi HP boleh dimatikan per jenis (status, pesan, akun, gps). */
    fun notifAktif(jenis: String): Boolean = prefs.getBoolean("notif_$jenis", true)
    fun aturNotif(jenis: String, aktif: Boolean) = prefs.edit().putBoolean("notif_$jenis", aktif).apply()

    fun simpan(result: AdminApi.LoginResult) {
        prefs.edit()
            .putString(KEY_TOKEN, result.token)
            .putString(KEY_NAMA, result.admin.nama)
            .putInt(KEY_ID, result.admin.id)
            .putBoolean(KEY_PEMILIK, result.admin.pemilik)
            .putLong(KEY_NOTIF, result.notifikasiTerakhirId)
            .apply()
    }

    fun perbaruiAdmin(admin: Admin) {
        prefs.edit().putString(KEY_NAMA, admin.nama).putInt(KEY_ID, admin.id).putBoolean(KEY_PEMILIK, admin.pemilik).apply()
    }

    fun hapus() {
        val simpanNotif = listOf("status", "pesan", "akun", "gps").associateWith { notifAktif(it) }
        prefs.edit().clear().apply()
        simpanNotif.forEach { (k, v) -> aturNotif(k, v) }
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_NAMA = "nama"
        const val KEY_ID = "id"
        const val KEY_PEMILIK = "pemilik"
        const val KEY_NOTIF = "notifikasi_terakhir_id"
    }
}
