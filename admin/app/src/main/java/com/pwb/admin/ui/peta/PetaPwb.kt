package com.pwb.admin.ui.peta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.pwb.admin.data.Armada
import com.pwb.admin.data.ArmadaTruk
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.io.File

/* Warna sama dengan peta di website (public/css/pwb-tracking-map.css) */
private const val RUTE_BIRU = 0xFF1553B5.toInt()
private const val JEJAK_ORANYE = 0xFFF97316.toInt()
private const val PIN_ASAL = 0xFF1553B5.toInt()
private const val PIN_TUJUAN = 0xFFCC2724.toInt()
private const val PIN_PABRIK = 0xFFF0CC1B.toInt()
private const val PIN_PABRIK_TEKS = 0xFF1F2937.toInt()
private const val TRUK_NAVY = 0xFF06316B.toInt()
private const val TRUK_HIJAU = 0xFF16A34A.toInt()
private const val TRUK_ABU = 0xFF94A3B8.toInt()
private const val TRUK_TERPILIH = 0xFFE02B2B.toInt()

/* =====================================================================
 * Data peta pengiriman — JSON sama dengan atribut data-map di website.
 * ===================================================================== */
class DataPeta(
    val pins: List<Pin>,
    val rute: List<GeoPoint>,
    val truk: List<Pin>,
    val jejak: List<GeoPoint>,
) {
    class Pin(val jenis: String, val nama: String, val catatan: String?, val titik: GeoPoint)

    companion object {
        fun dari(json: String, jejak: List<Pair<Double, Double>>): DataPeta = try {
            val o = JSONObject(json)
            fun obj(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            fun titik(p: JSONObject): GeoPoint? {
                val lat = p.optString("lat").toDoubleOrNull() ?: return null
                val lng = p.optString("lng").toDoubleOrNull() ?: return null
                return GeoPoint(lat, lng)
            }
            val ruteArr = o.optJSONArray("route")
            DataPeta(
                pins = obj(o.optJSONArray("pins")).mapNotNull { p ->
                    titik(p)?.let { Pin(p.optString("type", "stop"), p.optString("name"), p.optString("note").ifBlank { null }, it) }
                },
                rute = (0 until (ruteArr?.length() ?: 0)).mapNotNull { i ->
                    ruteArr!!.optJSONArray(i)?.let { GeoPoint(it.optDouble(0), it.optDouble(1)) }
                },
                truk = obj(o.optJSONArray("trucks")).mapNotNull { t ->
                    titik(t)?.let { Pin("truck", t.optString("name"), t.optString("updated_at").ifBlank { null }, it) }
                },
                jejak = jejak.map { GeoPoint(it.first, it.second) },
            )
        } catch (e: Exception) {
            DataPeta(emptyList(), emptyList(), emptyList(), jejak.map { GeoPoint(it.first, it.second) })
        }
    }
}

/** Peta satu pengiriman: pin A/B/pabrik, rute rencana (biru), jejak GPS sebenarnya (oranye), posisi truk. */
@Composable
fun PetaPengiriman(data: DataPeta, modifier: Modifier = Modifier, refitKey: Int = 0) {
    val map = rememberPeta()
    val sudah = remember { booleanArrayOf(false) }
    LaunchedEffect(data) {
        gambarPengiriman(map, data)
        if (!sudah[0]) { pusatkan(map, data.pins.map { it.titik } + data.truk.map { it.titik } + data.rute + data.jejak); sudah[0] = true }
    }
    LaunchedEffect(refitKey) {
        if (refitKey > 0) pusatkan(map, data.pins.map { it.titik } + data.truk.map { it.titik } + data.rute + data.jejak, animasi = true)
    }
    AndroidView(factory = { map }, modifier = modifier)
}

/** Peta semua truk. Ketuk truk → onPilih(id). Truk terpilih bertanda merah. */
@Composable
fun PetaArmada(
    armada: Armada,
    terpilihId: Int?,
    onPilih: (Int) -> Unit,
    modifier: Modifier = Modifier,
    refitKey: Int = 0,
    fokus: ArmadaTruk? = null,
) {
    val map = rememberPeta()
    val pilih = rememberUpdatedState(onPilih)
    val sudah = remember { booleanArrayOf(false) }

    LaunchedEffect(armada, terpilihId) {
        gambarArmada(map, armada, terpilihId) { pilih.value(it) }
        if (!sudah[0]) {
            pusatkan(map, titikArmada(armada))
            sudah[0] = true
        }
    }
    LaunchedEffect(refitKey) { if (refitKey > 0) pusatkan(map, titikArmada(armada), animasi = true) }
    LaunchedEffect(fokus?.id, fokus?.lat, fokus?.lng) {
        val lat = fokus?.lat
        val lng = fokus?.lng
        if (lat != null && lng != null) {
            map.controller.animateTo(GeoPoint(lat, lng), maxOf(map.zoomLevelDouble, 13.0), 600L)
        }
    }
    AndroidView(factory = { map }, modifier = modifier)
}

private fun titikArmada(a: Armada): List<GeoPoint> =
    a.truk.filter { it.adaLokasi }.map { GeoPoint(it.lat!!, it.lng!!) } +
        listOfNotNull(a.pabrik?.let { GeoPoint(it.lat, it.lng) })

/* =====================================================================
 * Bagian dalam
 * ===================================================================== */

@Composable
private fun rememberPeta(): MapView {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val map = remember {
        siapkanOsmdroid(context)
        PetaView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            map.onDetach()
        }
    }
    return map
}

/** Selama jari di atas peta, halaman di sekelilingnya tidak ikut bergeser. */
private class PetaView(context: Context) : MapView(context) {
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE ->
                parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.dispatchTouchEvent(ev)
    }
}

private fun siapkanOsmdroid(context: Context) {
    Configuration.getInstance().apply {
        load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        userAgentValue = context.packageName      // wajib menurut kebijakan tile OpenStreetMap
        val base = File(context.cacheDir, "osmdroid")
        osmdroidBasePath = base
        osmdroidTileCache = File(base, "tiles")
    }
}

private fun gambarPengiriman(map: MapView, d: DataPeta) {
    val ctx = map.context
    map.overlays.clear()

    if (d.rute.size > 1) {
        map.overlays.add(garis(map, d.rute, 0xE6FFFFFF.toInt(), 9f))
        map.overlays.add(garis(map, d.rute, RUTE_BIRU, 5f))
    } else if (d.pins.size > 1) {
        map.overlays.add(garis(map, d.pins.map { it.titik }, (RUTE_BIRU and 0x00FFFFFF) or 0xB3000000.toInt(), 3f, putus = true))
    }
    if (d.jejak.size > 1) map.overlays.add(garis(map, d.jejak, JEJAK_ORANYE, 4f))

    d.pins.forEach { p ->
        val (warna, label, teks) = when (p.jenis) {
            "origin" -> Triple(PIN_ASAL, "A", android.graphics.Color.WHITE)
            "destination" -> Triple(PIN_TUJUAN, "B", android.graphics.Color.WHITE)
            else -> Triple(PIN_PABRIK, "•", PIN_PABRIK_TEKS)
        }
        map.overlays.add(Marker(map).apply {
            position = p.titik
            icon = ikonBulat(ctx, 32, warna, label, teks)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = p.nama
            snippet = p.catatan
        })
    }
    d.truk.forEach { t ->
        map.overlays.add(Marker(map).apply {
            position = t.titik
            icon = ikonBulat(ctx, 44, TRUK_NAVY, "🚚", android.graphics.Color.WHITE)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = t.nama
            snippet = t.catatan?.let { "Diperbarui: $it" }
        })
    }
    map.overlays.add(CopyrightOverlay(ctx))
    map.invalidate()
}

private fun gambarArmada(map: MapView, a: Armada, terpilihId: Int?, onPilih: (Int) -> Unit) {
    val ctx = map.context
    map.overlays.clear()

    a.pabrik?.let { p ->
        val pusat = GeoPoint(p.lat, p.lng)
        map.overlays.add(Polygon(map).apply {
            setPoints(Polygon.pointsAsCircle(pusat, p.radius))
            fillPaint.color = 0x2E1553B5
            outlinePaint.color = RUTE_BIRU
            outlinePaint.strokeWidth = 2 * map.resources.displayMetrics.density
            infoWindow = null
        })
        map.overlays.add(Marker(map).apply {
            position = pusat
            icon = ikonBulat(ctx, 34, PIN_PABRIK, "🏭", PIN_PABRIK_TEKS)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = p.nama
            setOnMarkerClickListener { _, _ -> true }
        })
    }

    // Truk terpilih digambar paling akhir supaya di atas
    a.truk.filter { it.adaLokasi }.sortedBy { it.id == terpilihId }.forEach { t ->
        val warna = when {
            t.id == terpilihId -> TRUK_TERPILIH
            t.lama -> TRUK_ABU
            t.pesanan != null -> TRUK_NAVY
            else -> TRUK_HIJAU
        }
        map.overlays.add(Marker(map).apply {
            position = GeoPoint(t.lat!!, t.lng!!)
            icon = ikonBulat(ctx, if (t.id == terpilihId) 50 else 42, warna, "🚚", android.graphics.Color.WHITE)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            setOnMarkerClickListener { _, _ -> onPilih(t.id); true }
        })
    }
    map.overlays.add(CopyrightOverlay(ctx))
    map.invalidate()
}

private fun pusatkan(map: MapView, titik: List<GeoPoint>, animasi: Boolean = false) {
    val jalankan = {
        when {
            titik.size > 1 -> {
                val pad = (40 * map.resources.displayMetrics.density).toInt()
                map.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(titik), animasi, pad)
                if (map.zoomLevelDouble > 15.0) map.controller.setZoom(15.0)
            }
            titik.size == 1 -> {
                map.controller.setZoom(13.0)
                map.controller.setCenter(titik[0])
            }
            else -> {
                map.controller.setZoom(5.0)
                map.controller.setCenter(GeoPoint(-1.0, 116.5))   // Kalimantan Timur
            }
        }
    }
    if (map.width > 0 && map.height > 0) jalankan() else map.addOnFirstLayoutListener { _, _, _, _, _ -> jalankan() }
}

private fun garis(map: MapView, titik: List<GeoPoint>, warna: Int, lebarDp: Float, putus: Boolean = false): Polyline {
    val d = map.resources.displayMetrics.density
    return Polyline(map).apply {
        setPoints(titik)
        infoWindow = null
        outlinePaint.apply {
            color = warna
            strokeWidth = lebarDp * d
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
            if (putus) pathEffect = DashPathEffect(floatArrayOf(8 * d, 8 * d), 0f)
        }
    }
}

private fun ikonBulat(context: Context, ukuranDp: Int, isi: Int, teks: String, warnaTeks: Int): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val bayangan = 4 * d
    val ukuran = (ukuranDp * d).toInt()
    val penuh = (ukuran + bayangan * 2).toInt()
    val bmp = Bitmap.createBitmap(penuh, penuh, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = penuh / 2f
    val r = ukuran / 2f - 1.5f * d

    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = isi
        setShadowLayer(bayangan, 0f, 1.5f * d, 0x55000000)
        c.drawCircle(cx, cx, r, this)
    }
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = android.graphics.Color.WHITE
        strokeWidth = 3 * d
        c.drawCircle(cx, cx, r, this)
    }
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = warnaTeks
        textAlign = Paint.Align.CENTER
        textSize = ukuran * 0.45f
        isFakeBoldText = true
        val y = cx - (descent() + ascent()) / 2
        c.drawText(teks, cx, y, this)
    }
    return BitmapDrawable(context.resources, bmp)
}
