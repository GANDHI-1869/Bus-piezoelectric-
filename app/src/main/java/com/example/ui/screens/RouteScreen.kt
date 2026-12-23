package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.GpsPoint
import com.example.model.PassengerFareCalculator
import com.example.model.RouteStop
import com.example.model.TelemetryUiState
import com.example.ui.components.MetricStatChip
import com.example.ui.components.QuickLegendDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.RouteIndigo
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RouteScreen(
    state: TelemetryUiState,
    passengerMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pkt = state.packet
    val gps = pkt.gps
    val (nextStop, etaMins) = PassengerFareCalculator.nextStopAndEta(
        stops = state.routeStops,
        progressPct = gps.routeProgressPct,
        speedKmh = gps.speedKmh
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Real Interactive OpenStreetMap View
            item {
                SectionHeader(
                    title = "Live Street Map",
                    accent = PiezoCyan,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickLegendDot(PiezoCyan, "Trail")
                            QuickLegendDot(SolarAmber, "Stops")
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard(
                    backgroundColor = SlateSurface,
                    borderColor = SlateBorder
                ) {
                    RealTransitMapView(
                        stops = state.routeStops,
                        trail = state.breadcrumbTrail,
                        currentLat = gps.lat,
                        currentLng = gps.lng,
                        headingDeg = gps.headingDeg,
                        progressPct = gps.routeProgressPct,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = PiezoCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (passengerMode) {
                                    "Next: ${nextStop?.name ?: "Terminal"}"
                                } else {
                                    "${String.format(Locale.US, "%.4f", gps.lat)}, ${String.format(Locale.US, "%.4f", gps.lng)}"
                                },
                                fontFamily = if (passengerMode) MaterialTheme.typography.bodySmall.fontFamily else JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = if (passengerMode) {
                                if (etaMins <= 0) "ARRIVING NOW" else "ETA $etaMins MINS"
                            } else {
                                "OPENSTREETMAP • CACHED"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PiezoCyan
                        )
                    }
                }
            }

            // Passenger-friendly Next Stop / ETA / Speed OR Engineer Compass / Trip Stats
            item {
                TelemetryCard {
                    if (passengerMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricStatChip(
                                "NEXT STOP",
                                nextStop?.name ?: "Terminal",
                                TextPrimary,
                                Modifier.weight(1.3f)
                            )
                            MetricStatChip(
                                "ETA",
                                if (etaMins <= 0) "Now" else "$etaMins min",
                                PiezoCyan,
                                Modifier.weight(0.7f)
                            )
                            MetricStatChip(
                                "SPEED",
                                "${String.format(Locale.US, "%.0f", gps.speedKmh)} km/h",
                                RouteIndigo,
                                Modifier.weight(0.85f)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompassDial(
                                headingDeg = gps.headingDeg,
                                modifier = Modifier.size(92.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricStatChip(
                                        "SPEED",
                                        "${String.format(Locale.US, "%.1f", gps.speedKmh)} km/h",
                                        PiezoCyan,
                                        Modifier.weight(1f)
                                    )
                                    MetricStatChip(
                                        "HEADING",
                                        "${gps.headingDeg.toInt()}° ${cardinalDir(gps.headingDeg)}",
                                        RouteIndigo,
                                        Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricStatChip(
                                        "TRIP DIST",
                                        "${String.format(Locale.US, "%.2f", state.tripDistanceKm)} km",
                                        TextPrimary,
                                        Modifier.weight(1f)
                                    )
                                    MetricStatChip(
                                        "PROGRESS",
                                        "${gps.routeProgressPct}%",
                                        BatteryEmerald,
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (gps.routeProgressPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = PiezoCyan,
                        trackColor = SlateSurfaceElevated
                    )
                }
            }

            // Stop Timeline
            item {
                SectionHeader(title = "Route Stops", accent = SolarAmber)
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard {
                    val nextIndex = state.routeStops.indexOfFirst { it.progressPct > gps.routeProgressPct }
                        .let { if (it == -1) state.routeStops.lastIndex else it }

                    state.routeStops.forEachIndexed { idx, stop ->
                        val passed = gps.routeProgressPct >= stop.progressPct
                        val isNext = idx == nextIndex && !passed
                        val iconTint = when {
                            passed -> BatteryEmerald
                            isNext -> SolarAmber
                            else -> TextMuted
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    passed -> Icons.Rounded.CheckCircle
                                    isNext -> Icons.Rounded.RadioButtonChecked
                                    else -> Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = if (passed) "Passed" else if (isNext) "Next stop" else "Upcoming",
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stop.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (passed || isNext) TextPrimary else TextSecondary
                                )
                                Text(
                                    text = if (passengerMode) {
                                        "Stop ${stop.code}"
                                    } else {
                                        "${stop.code} • ${String.format(Locale.US, "%.4f", stop.lat)}, ${String.format(Locale.US, "%.4f", stop.lng)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Text(
                                text = when {
                                    passed -> "PASSED"
                                    isNext -> "NEXT"
                                    else -> "${stop.progressPct}%"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = iconTint
                            )
                        }
                        if (idx < state.routeStops.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 32.dp)
                                    .height(1.dp)
                                    .background(SlateBorder)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun RealTransitMapView(
    stops: List<RouteStop>,
    trail: List<GpsPoint>,
    currentLat: Double,
    currentLng: Double,
    headingDeg: Double,
    progressPct: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cd = stringResource(R.string.cd_route_map)

    var followBus by remember { mutableStateOf(false) }
    var hasFittedRoute by remember { mutableStateOf(false) }

    // Configure osmdroid cache in app-private cache dir (zero storage permissions needed)
    remember(context) {
        val osmdroidBase = File(context.cacheDir, "osmdroid").apply { mkdirs() }
        val tileCache = File(osmdroidBase, "tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            osmdroidBasePath = osmdroidBase
            osmdroidTileCache = tileCache
            userAgentValue = "PiezoSolarBus/1.0 (${context.packageName})"
        }
        true
    }

    val greenPrimaryArgb = PiezoCyan.toArgb()
    val emeraldArgb = BatteryEmerald.toArgb()
    val tealArgb = RouteIndigo.toArgb()
    val amberArgb = SolarAmber.toArgb()

    val passedStopIcon = remember(context) { createStopDrawable(context, emeraldArgb) }
    val upcomingStopIcon = remember(context) { createStopDrawable(context, amberArgb) }
    val busIcon = remember(context) { createBusDrawable(context, greenPrimaryArgb) }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
            maxZoomLevel = 19.5
            controller.setZoom(13.5)
            controller.setCenter(GeoPoint(currentLat, currentLng))

            // Let users pan/pinch the map smoothly inside LazyColumn
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                false
            }
        }
    }

    // Lifecycle management for MapView
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    // Overlays kept stable across live telemetry updates
    val plannedRouteLine = remember(mapView) {
        Polyline(mapView).apply {
            outlinePaint.color = tealArgb
            outlinePaint.strokeWidth = 7f
            outlinePaint.alpha = 180
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
        }
    }
    val breadcrumbLine = remember(mapView) {
        Polyline(mapView).apply {
            outlinePaint.color = greenPrimaryArgb
            outlinePaint.strokeWidth = 10f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
        }
    }
    val busMarker = remember(mapView) {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = busIcon
            title = "PiezoSolar Bus #04"
            isFlat = true
        }
    }

    val fitRouteBounds: () -> Unit = {
        if (stops.size >= 2) {
            val pts = stops.map { GeoPoint(it.lat, it.lng) } + GeoPoint(currentLat, currentLng)
            val box = BoundingBox.fromGeoPointsSafe(pts)
            mapView.post {
                if (mapView.width > 0 && mapView.height > 0) {
                    mapView.zoomToBoundingBox(box, true, 90)
                }
            }
        } else {
            mapView.controller.animateTo(GeoPoint(currentLat, currentLng), 14.5, 400L)
        }
    }

    LaunchedEffect(stops) {
        if (!hasFittedRoute && stops.size >= 2) {
            hasFittedRoute = true
            fitRouteBounds()
        }
    }

    Box(modifier = modifier.semantics { contentDescription = cd }) {
        AndroidView(
            factory = { mapView },
            update = { mv ->
                mv.overlays.clear()

                // 1. Planned corridor polyline
                if (stops.size >= 2) {
                    plannedRouteLine.setPoints(stops.map { GeoPoint(it.lat, it.lng) })
                    mv.overlays.add(plannedRouteLine)
                }

                // 2. Live breadcrumb trail
                if (trail.size >= 2) {
                    breadcrumbLine.setPoints(trail.map { GeoPoint(it.lat, it.lng) })
                    mv.overlays.add(breadcrumbLine)
                }

                // 3. Stop markers with info popups
                stops.forEach { stop ->
                    val passed = progressPct >= stop.progressPct
                    val marker = Marker(mv).apply {
                        position = GeoPoint(stop.lat, stop.lng)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = if (passed) passedStopIcon else upcomingStopIcon
                        title = "${stop.name} (${stop.code})"
                        snippet = if (passed) "Stop passed" else "Scheduled at ${stop.progressPct}% route"
                    }
                    mv.overlays.add(marker)
                }

                // 4. Directional live bus marker
                val busGeo = GeoPoint(currentLat, currentLng)
                busMarker.position = busGeo
                busMarker.rotation = -headingDeg.toFloat()
                busMarker.snippet = "Heading ${headingDeg.toInt()}° • Progress $progressPct%"
                mv.overlays.add(busMarker)

                if (followBus) {
                    mv.controller.animateTo(busGeo)
                }
                mv.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Compact eco-white map controls (top-end)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 3.dp
            ) {
                Column {
                    IconButton(
                        onClick = { mapView.controller.zoomIn() },
                        modifier = Modifier.testTag("map_zoom_in_button")
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Zoom in",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(1.dp)
                            .background(SlateBorder)
                    )
                    IconButton(
                        onClick = { mapView.controller.zoomOut() },
                        modifier = Modifier.testTag("map_zoom_out_button")
                    ) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = "Zoom out",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (followBus) PiezoCyan else SlateSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, if (followBus) PiezoCyan else SlateBorder),
                shadowElevation = 3.dp
            ) {
                IconButton(
                    onClick = {
                        followBus = !followBus
                        if (followBus) {
                            mapView.controller.animateTo(GeoPoint(currentLat, currentLng), 15.0, 450L)
                        }
                    },
                    modifier = Modifier.testTag("map_follow_bus_button")
                ) {
                    Icon(
                        imageVector = if (followBus) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed,
                        contentDescription = if (followBus) "Stop following bus" else "Follow bus",
                        tint = if (followBus) Color.White else PiezoCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 3.dp
            ) {
                IconButton(
                    onClick = {
                        followBus = false
                        fitRouteBounds()
                    },
                    modifier = Modifier.testTag("map_fit_route_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitScreen,
                        contentDescription = "Fit entire route",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun createStopDrawable(context: Context, fillColor: Int): Drawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (20f * density).toInt().coerceAtLeast(24)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val c = sizePx / 2f
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(60, 16, 34, 24)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    canvas.drawCircle(c, c, c - density, borderPaint)
    canvas.drawCircle(c, c, c - density, ringPaint)
    canvas.drawCircle(c, c, c * 0.62f, fillPaint)
    return BitmapDrawable(context.resources, bmp)
}

private fun createBusDrawable(context: Context, fillColor: Int): Drawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (36f * density).toInt().coerceAtLeast(42)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val c = sizePx / 2f

    // Soft halo
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        alpha = 55
        style = Paint.Style.FILL
    }
    canvas.drawCircle(c, c, c - density, haloPaint)

    // White backing circle
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(c, c, c * 0.72f, whitePaint)

    // Eco-green filled circle
    val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(c, c, c * 0.58f, circlePaint)

    // White directional arrow pointing North (rotated by headingDeg)
    val arrow = AndroidPath().apply {
        moveTo(c, c - c * 0.36f)
        lineTo(c + c * 0.26f, c + c * 0.22f)
        lineTo(c, c + c * 0.08f)
        lineTo(c - c * 0.26f, c + c * 0.22f)
        close()
    }
    canvas.drawPath(arrow, whitePaint)
    return BitmapDrawable(context.resources, bmp)
}

@Composable
private fun CompassDial(
    headingDeg: Double,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_compass)
    Box(
        modifier = modifier.semantics { contentDescription = cd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f - 4.dp.toPx()
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = SlateSurfaceElevated, radius = r, center = c)
            drawCircle(color = SlateBorder, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))

            // Tick marks
            for (deg in 0 until 360 step 30) {
                val rad = (deg - 90) * PI / 180.0
                val inner = if (deg % 90 == 0) r - 10.dp.toPx() else r - 5.dp.toPx()
                drawLine(
                    color = if (deg == 0) PiezoCyan else TextMuted,
                    start = Offset(c.x + (cos(rad) * inner).toFloat(), c.y + (sin(rad) * inner).toFloat()),
                    end = Offset(c.x + (cos(rad) * r).toFloat(), c.y + (sin(rad) * r).toFloat()),
                    strokeWidth = if (deg % 90 == 0) 2.5f else 1.5f
                )
            }

            // Needle
            rotate(degrees = headingDeg.toFloat(), pivot = c) {
                val north = Path().apply {
                    moveTo(c.x, c.y - r + 14.dp.toPx())
                    lineTo(c.x + 6.dp.toPx(), c.y + 4.dp.toPx())
                    lineTo(c.x - 6.dp.toPx(), c.y + 4.dp.toPx())
                    close()
                }
                drawPath(north, color = PiezoCyan)
            }
            drawCircle(color = TextPrimary, radius = 3.dp.toPx(), center = c)
        }
        Text(
            text = "N",
            style = MaterialTheme.typography.labelSmall,
            color = PiezoCyan,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
        )
    }
}

private fun cardinalDir(deg: Double): String {
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((deg + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
    return dirs[idx]
}
