package com.pwb.app.location

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Menerima sinyal dari website (lihat App\Support\Live di server).
 * Pesan data {tipe: "live", detik: 5} = admin sedang membuka peta → kirim lokasi sekarang
 * dan tiap beberapa detik, walau aplikasi tertutup atau HP sedang tidur.
 */
class PwbFcmService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        if (!LocationSender.sudahLogin(this)) return
        when (message.data["tipe"]) {
            "live" -> {
                val detik = message.data["detik"]?.toIntOrNull() ?: 5
                Konfigurasi.aktifkanLive(this, detik)
                LocationService.bangunkan(this)
            }
        }
    }

    override fun onNewToken(token: String) {
        PushFirebase.kirimToken(applicationContext, token)
    }
}
