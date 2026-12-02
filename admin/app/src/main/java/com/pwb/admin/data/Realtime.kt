package com.pwb.admin.data

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Sambungan ke server realtime PWB (Express + WebSocket di VPS, wss://domain/realtime).
 * Server mendorong posisi truk begitu HP supir mengirim lokasi, jadi peta tidak perlu
 * menunggu putaran pembaruan. Bila sambungan putus, peta tetap memperbarui berkala.
 */
data class RealtimeInfo(val url: String, val token: String)

sealed interface KejadianRealtime {
    data object Tersambung : KejadianRealtime
    data object Terputus : KejadianRealtime
    data class Lokasi(val id: Int, val lat: Double, val lng: Double, val waktuMs: Long) : KejadianRealtime
    data object Segarkan : KejadianRealtime
}

object Realtime {

    private val klien by lazy {
        OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)   // jaga koneksi di jaringan seluler
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }

    /** Satu kali sambungan; selesai (flow berakhir) saat koneksi putus. */
    private fun sekali(info: RealtimeInfo): Flow<KejadianRealtime> = callbackFlow {
        val req = Request.Builder().url(info.url + "?token=" + java.net.URLEncoder.encode(info.token, "UTF-8")).build()
        val ws = klien.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(KejadianRealtime.Tersambung)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val o = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (o.optString("tipe")) {
                    "lokasi" -> o.optJSONObject("truk")?.let { t ->
                        trySend(KejadianRealtime.Lokasi(t.optInt("id"), t.optDouble("lat"), t.optDouble("lng"), t.optLong("waktu_ms")))
                    }
                    "segarkan" -> trySend(KejadianRealtime.Segarkan)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { close() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { close() }
        })
        awaitClose { ws.cancel() }
    }

    /**
     * Tersambung terus selama dikumpulkan; putus → sambung ulang bertahap (2 → 30 detik).
     * [info] dipanggil tiap kali menyambung supaya token terbaru (dari data armada) yang dipakai.
     */
    fun ikuti(info: () -> RealtimeInfo?): Flow<KejadianRealtime> = flow {
        var jeda = 2_000L
        while (true) {
            val i = info()
            if (i != null) {
                var tersambung = false
                sekali(i).collect {
                    if (it is KejadianRealtime.Tersambung) { tersambung = true; jeda = 2_000L }
                    emit(it)
                }
                if (tersambung) emit(KejadianRealtime.Terputus)
            }
            delay(jeda)
            jeda = (jeda * 2).coerceAtMost(30_000L)
        }
    }
}
