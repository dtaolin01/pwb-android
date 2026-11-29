package com.pwb.checker.ui.home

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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

/* =====================================================================
 * Data peta — format SAMA dengan JSON `data-map` di website
 * (App\Support\PetaPengiriman::untuk($p)):
 *
 * {
 *   "pins":   [{ "type": "origin|destination|stop", "name": "...", "note": "...", "lat": .., "lng": .. }],
 *   "route":  [[lat, lng], [lat, lng], ...],
 *   "trucks": [{ "name": "...", "updated_at": "...", "lat": .., "lng": .. }]
 * }
 * ===================================================================== */

data class MapPin(
    val type: String,          // origin | destination | stop
    val name: String,
    val note: String?,
    val lat: Double,
    val lng: Double
)

data class MapTruck(
    val name: String,
    val updatedAt: String?,
    val lat: Double,
    val lng: Double
)

data class TrackingMapData(
    val pins: List<MapPin> = emptyList(),
    val route: List<GeoPoint> = emptyList(),
    val trucks: List<MapTruck> = emptyList()
) {
    companion object {
        /** Parse JSON yang sama dengan atribut data-map di website. */
        fun fromJson(json: String): TrackingMapData = try {
            val o = JSONObject(json)
            TrackingMapData(
                pins = o.optJSONArray("pins").objects().mapNotNull { p ->
                    val lat = p.optDoubleOrNull("lat") ?: return@mapNotNull null
                    val lng = p.optDoubleOrNull("lng") ?: return@mapNotNull null
                    val type = p.optString("type").takeIf { it in setOf("origin", "destination", "stop") } ?: "stop"
                    MapPin(type, p.optString("name"), p.optString("note").ifBlank { null }, lat, lng)
                },
                route = o.optJSONArray("route").let { arr ->
                    (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                        when (val item = arr!!.get(i)) {
                            is JSONArray -> GeoPoint(item.getDouble(0), item.getDouble(1))
                            is JSONObject -> {
                                val lat = item.optDoubleOrNull("lat")
                                val lng = item.optDoubleOrNull("lng")
                                if (lat != null && lng != null) GeoPoint(lat, lng) else null
                            }
                            else -> null
                        }
                    }
                },
                trucks = o.optJSONArray("trucks").objects().mapNotNull { t ->
                    val lat = t.optDoubleOrNull("lat") ?: return@mapNotNull null
                    val lng = t.optDoubleOrNull("lng") ?: return@mapNotNull null
                    MapTruck(t.optString("name"), t.optString("updated_at").ifBlank { null }, lat, lng)
                }
            )
        } catch (e: Exception) {
            TrackingMapData()
        }

        private fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

        private fun JSONObject.optDoubleOrNull(key: String): Double? =
            if (has(key) && !isNull(key)) optString(key).toDoubleOrNull() else null
    }
}

/* =====================================================================
 * Peta (osmdroid = padanan Leaflet + tile OpenStreetMap di Android)
 * ===================================================================== */

// Warna sama dengan public/css/pwb-tracking-map.css di website
private const val ROUTE_BLUE = 0xFF1553B5.toInt()
private const val PIN_ORIGIN = 0xFF1553B5.toInt()     // .pwb-trk-marker--origin
private const val PIN_DEST = 0xFFCC2724.toInt()       // .pwb-trk-marker--destination
private const val PIN_STOP = 0xFFF0CC1B.toInt()       // .pwb-trk-marker--stop (pabrik)
private const val PIN_STOP_TEXT = 0xFF1F2937.toInt()
private const val PIN_TRUCK = 0xFF06316B.toInt()      // .pwb-trk-marker--truck

/**
 * @param interactive true = peta bisa digeser (1 jari), di-zoom (cubit 2 jari / ketuk 2x / tombol +-)
 * @param refitKey    ubah nilainya untuk memusatkan ulang peta ke semua titik
 */
@Composable
fun PwbTrackingMap(
    data: TrackingMapData,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    refitKey: Int = 0,
    /** Lingkaran area pabrik (meter) di sekitar pin pabrik ("stop"), null = tidak digambar */
    radiusPabrikM: Double? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        setupOsmdroid(context)
        PwbMapView(context, interactive).apply {
            setTileSource(TileSourceFactory.MAPNIK)          // tile.openstreetmap.org
            setMultiTouchControls(interactive)
            zoomController.setVisibility(
                if (interactive) CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT
                else CustomZoomButtonsController.Visibility.NEVER
            )
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
        }
    }

    // Ikuti siklus hidup layar (wajib untuk osmdroid)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    // Posisi/zoom hanya diatur otomatis saat pertama tampil (atau tombol pusatkan),
    // supaya geseran pengguna tidak hilang setiap data diperbarui.
    val sudahDipusatkan = remember { booleanArrayOf(false) }
    LaunchedEffect(data, radiusPabrikM) {
        renderMap(mapView, data, radiusPabrikM, fit = !sudahDipusatkan[0])
        sudahDipusatkan[0] = true
    }
    LaunchedEffect(refitKey) { if (refitKey > 0) fitMap(mapView, data, animated = true) }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/**
 * MapView yang ramah scroll: selama jari di atas peta, halaman di sekelilingnya
 * tidak ikut bergeser, sehingga peta bisa digeser (1 jari) dan di-zoom (cubit 2 jari).
 */
private class PwbMapView(context: Context, private val interactive: Boolean) : MapView(context) {
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!interactive) return false                       // peta diam: sentuhan diabaikan
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE ->
                parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.dispatchTouchEvent(ev)
    }
}

private fun setupOsmdroid(context: Context) {
    Configuration.getInstance().apply {
        load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        userAgentValue = context.packageName      // wajib menurut kebijakan tile OSM
        val base = File(context.cacheDir, "osmdroid")
        osmdroidBasePath = base
        osmdroidTileCache = File(base, "tiles")
    }
}

/** Sama dengan urutan di pwb-tracking-map.js: pin → rute → truk → fitBounds. */
private fun renderMap(map: MapView, data: TrackingMapData, radiusPabrikM: Double? = null, fit: Boolean = true) {
    val ctx = map.context
    map.overlays.clear()

    // Area pabrik
    val pabrik = data.pins.firstOrNull { it.type == "stop" }
    if (pabrik != null && radiusPabrikM != null && radiusPabrikM > 0) {
        map.overlays.add(Polygon(map).apply {
            setPoints(Polygon.pointsAsCircle(GeoPoint(pabrik.lat, pabrik.lng), radiusPabrikM))
            fillPaint.color = 0x2E1553B5
            outlinePaint.color = ROUTE_BLUE
            outlinePaint.strokeWidth = 2 * map.resources.displayMetrics.density
            infoWindow = null
        })
    }

    val pinPoints = data.pins.map { GeoPoint(it.lat, it.lng) }

    // Garis rute
    if (data.route.size > 1) {
        // tepi putih di bawah supaya rute jelas
        map.overlays.add(routeLine(map, data.route, 0xE6FFFFFF.toInt(), 9f))
        map.overlays.add(routeLine(map, data.route, ROUTE_BLUE, 5f))
    } else if (pinPoints.size > 1) {
        // tidak ada rute jalan → garis lurus putus-putus
        map.overlays.add(routeLine(map, pinPoints, (ROUTE_BLUE and 0x00FFFFFF) or 0xB3000000.toInt(), 3f, dashed = true))
    }

    // Pin pengiriman (A = asal, B = tujuan, • = singgah)
    data.pins.forEach { pin ->
        val (fill, label) = when (pin.type) {
            "origin" -> PIN_ORIGIN to "A"
            "destination" -> PIN_DEST to "B"
            else -> PIN_STOP to "•"
        }
        val textColor = if (pin.type == "stop") PIN_STOP_TEXT else android.graphics.Color.WHITE
        map.overlays.add(Marker(map).apply {
            position = GeoPoint(pin.lat, pin.lng)
            icon = circleIcon(ctx, 32, fill, label, textColor)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = pin.name
            snippet = pin.note
        })
    }

    // Posisi truk (paling atas)
    data.trucks.forEach { truck ->
        map.overlays.add(Marker(map).apply {
            position = GeoPoint(truck.lat, truck.lng)
            icon = circleIcon(ctx, 44, PIN_TRUCK, "\uD83D\uDE9A", android.graphics.Color.WHITE)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = truck.name
            snippet = truck.updatedAt?.let { "Diperbarui: $it" }
        })
    }

    map.overlays.add(CopyrightOverlay(ctx))   // atribusi © OpenStreetMap (wajib)
    if (fit) fitMap(map, data, animated = false)
    map.invalidate()
}

/** Sama dengan fitBounds(padding 50, maxZoom 15) di website. */
private fun fitMap(map: MapView, data: TrackingMapData, animated: Boolean) {
    val points = data.pins.map { GeoPoint(it.lat, it.lng) } +
        data.trucks.map { GeoPoint(it.lat, it.lng) } +
        data.route

    val apply = {
        when {
            points.size > 1 -> {
                val box = BoundingBox.fromGeoPointsSafe(points)
                val padding = (32 * map.resources.displayMetrics.density).toInt()   // kartu kecil; website 50px
                map.zoomToBoundingBox(box, animated, padding)
                if (map.zoomLevelDouble > 15.0) map.controller.setZoom(15.0)
            }
            points.size == 1 -> {
                map.controller.setZoom(13.0)
                map.controller.setCenter(points[0])
            }
            else -> {
                map.controller.setZoom(5.0)
                map.controller.setCenter(GeoPoint(-2.5, 118.0))   // Indonesia
            }
        }
    }
    if (map.width > 0 && map.height > 0) apply() else map.addOnFirstLayoutListener { _, _, _, _, _ -> apply() }
}

private fun routeLine(
    map: MapView,
    points: List<GeoPoint>,
    color: Int,
    widthDp: Float,
    dashed: Boolean = false
): Polyline {
    val d = map.resources.displayMetrics.density
    return Polyline(map).apply {
        setPoints(points)
        infoWindow = null
        outlinePaint.apply {
            this.color = color
            strokeWidth = widthDp * d
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
            if (dashed) pathEffect = DashPathEffect(floatArrayOf(8 * d, 8 * d), 0f)
        }
    }
}

/** Marker bulat seperti .pwb-trk-marker di website. */
private fun circleIcon(
    context: Context,
    sizeDp: Int,
    fill: Int,
    text: String,
    textColor: Int,
    border: Int = android.graphics.Color.WHITE
): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val shadow = 4 * d
    val size = (sizeDp * d).toInt()
    val full = (size + shadow * 2).toInt()
    val bmp = Bitmap.createBitmap(full, full, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = full / 2f
    val r = size / 2f - 1.5f * d

    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fill
        setShadowLayer(shadow, 0f, 1.5f * d, 0x55000000)
        c.drawCircle(cx, cx, r, this)
    }
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = border
        strokeWidth = 3 * d
        c.drawCircle(cx, cx, r, this)
    }
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textAlign = Paint.Align.CENTER
        textSize = size * 0.45f
        isFakeBoldText = true
        val y = cx - (descent() + ascent()) / 2
        c.drawText(text, cx, y, this)
    }
    return BitmapDrawable(context.resources, bmp)
}
