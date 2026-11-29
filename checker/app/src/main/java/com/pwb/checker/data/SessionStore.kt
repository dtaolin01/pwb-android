package com.pwb.checker.data

import android.content.Context

/** Token login checker + ID notifikasi terakhir yang sudah ditampilkan. */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("pwb_checker", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString(KEY_TOKEN, null)
    val nama: String? get() = prefs.getString(KEY_NAMA, null)

    var notifikasiTerakhirId: Long
        get() = prefs.getLong(KEY_NOTIF, 0)
        set(value) = prefs.edit().putLong(KEY_NOTIF, value).apply()

    fun save(result: CheckerApi.LoginResult) {
        prefs.edit()
            .putString(KEY_TOKEN, result.token)
            .putString(KEY_NAMA, result.nama)
            .putLong(KEY_NOTIF, result.notifikasiTerakhirId)
            .apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_NAMA = "nama"
        const val KEY_NOTIF = "notifikasi_terakhir_id"
    }
}
