package com.pwb.app.data

import android.content.Context

/** Menyimpan token login supir agar tidak perlu login ulang setiap buka aplikasi. */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("pwb_session", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString(KEY_TOKEN, null)
    val namaSupir: String? get() = prefs.getString(KEY_NAMA, null)
    val plat: String? get() = prefs.getString(KEY_PLAT, null)
    val isLoggedIn: Boolean get() = token != null

    fun save(result: PwbApi.LoginResult) {
        prefs.edit()
            .putString(KEY_TOKEN, result.token)
            .putString(KEY_NAMA, result.namaSupir)
            .putString(KEY_PLAT, result.plat)
            .apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_NAMA = "nama_supir"
        const val KEY_PLAT = "plat"
    }
}
