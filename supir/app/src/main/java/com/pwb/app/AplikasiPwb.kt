package com.pwb.app

import android.app.Application
import com.pwb.app.location.PushFirebase

class AplikasiPwb : Application() {
    override fun onCreate() {
        super.onCreate()
        // Nyalakan Firebase dari nilai yang dikirim website (bila sudah diatur admin),
        // supaya sinyal "bangunkan HP" bisa diterima walau aplikasi sedang tertutup.
        PushFirebase.inisialisasi(this)
    }
}
