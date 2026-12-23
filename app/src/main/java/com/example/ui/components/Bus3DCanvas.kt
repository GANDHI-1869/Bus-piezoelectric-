package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.model.CameraPreset
import com.example.model.TelemetryPacket
import com.example.model.TwinOverlayState
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusWarning
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
        return Vec3(x / len, y / len, z / len)
    }
}

private data class Quad3D(
    val p0: Vec3,
    val p1: Vec3,
    val p2: Vec3,
    val p3: Vec3,
    val color: Color,
    val strokeColor: Color? = null,
    val strokeWidth: Float = 1.2f,
    val emissive: Boolean = false
)

/**
 * Interactive 3D software-projected Digital Twin renderer for the Piezo-Solar Smart Bus.
 * Runs fully offline at 60 FPS using Jetpack Compose Canvas with perspective projection,
 * painter's depth sorting, Lambertian shading, wheel spin, suspension dynamics,
 * roof solar glow, floor piezo pulse ripples, battery SoC rack, and passenger load zones.
 */
@Composable
fun Bus3DCanvas(
    packet: TelemetryPacket,
    overlay: TwinOverlayState,
    preset: CameraPreset,
    piezoPulseTimestampMs: Long,
    modifier: Modifier = Modifier
) {
    var targetYaw by remember { mutableFloatStateOf(preset.yawDeg) }
    var targetPitch by remember { mutableFloatStateOf(preset.pitchDeg) }
    var targetZoom by remember { mutableFloatStateOf(preset.zoom) }

    LaunchedEffect(preset) {
        targetYaw = preset.yawDeg
        targetPitch = preset.pitchDeg
        targetZoom = preset.zoom
    }

    val yawDeg by animateFloatAsState(
        targetValue = targetYaw,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "yaw"
    )
    val pitchDeg by animateFloatAsState(
        targetValue = targetPitch,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "pitch"
    )
    val zoom by animateFloatAsState(
        targetValue = targetZoom,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "zoom"
    )

    var wheelAngleRad by remember { mutableFloatStateOf(0f) }
    var simTimeSec by remember { mutableFloatStateOf(0f) }
    var lastFrameNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(packet.gps.speedKmh, overlay.autoOrbit) {
        lastFrameNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastFrameNanos != 0L) {
                    val dt = ((nanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    simTimeSec += dt
                    val speedRadPerSec = (packet.gps.speedKmh.toFloat() / 3.6f) / 0.45f
                    wheelAngleRad = (wheelAngleRad + speedRadPerSec * dt) % (2f * PI.toFloat())
                    if (overlay.autoOrbit) {
                        targetYaw = (targetYaw + dt * 18f) % 360f
                    }
                }
                lastFrameNanos = nanos
            }
        }
    }

    val cd = stringResource(R.string.cd_bus_3d)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = cd }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    targetYaw += pan.x * 0.35f
                    targetPitch = (targetPitch + pan.y * 0.28f).coerceIn(6f, 86f)
                    targetZoom = (targetZoom * gestureZoom).coerceIn(0.62f, 1.85f)
                }
            }
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        val baseScale = minOf(size.width, size.height) * 0.14f * zoom

        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)

        // Transform world -> camera space
        fun toCam(v: Vec3): Vec3 {
            val rx = v.x * cosY - v.z * sinY
            val rz = v.x * sinY + v.z * cosY
            val ry = v.y * cosP - rz * sinP
            val cz = v.y * sinP + rz * cosP
            return Vec3(rx, ry, cz + 12.2f)
        }

        fun project(cam: Vec3): Offset {
            val persp = 11.2f / cam.z.coerceAtLeast(1.8f)
            return Offset(
                x = cx + cam.x * baseScale * persp,
                y = cy - cam.y * baseScale * persp
            )
        }

        // Dynamic suspension motion tied to speed & piezo pulse
        val pulseAgeSec = ((System.currentTimeMillis() - piezoPulseTimestampMs).coerceAtLeast(0L)) / 1000f
        val pulseStrength = (1f - (pulseAgeSec / 1.15f)).coerceIn(0f, 1f)
        val speedFactor = (packet.gps.speedKmh.toFloat() / 45f).coerceIn(0f, 1.2f)
        val bobY = sin(simTimeSec * 4.5f) * 0.025f * speedFactor + sin(simTimeSec * 14f) * 0.018f * pulseStrength

        // Subtle animated ground grid synchronized with bus speed
        drawGroundGrid(
            speedKmh = packet.gps.speedKmh.toFloat(),
            simTimeSec = simTimeSec,
            toCam = ::toCam,
            project = ::project
        )

        val quads = mutableListOf<Quad3D>()

        // Soft shadow pad beneath bus
        quads.add(
            Quad3D(
                Vec3(-3.35f, -0.02f, -1.35f),
                Vec3(3.35f, -0.02f, -1.35f),
                Vec3(3.35f, -0.02f, 1.35f),
                Vec3(-3.35f, -0.02f, 1.35f),
                color = Color(0xFF102218).copy(alpha = 0.14f),
                emissive = true
            )
        )

        // Chassis dimensions (X: length -3.0..3.0, Y: height above ground, Z: width -1.05..1.05)
        val halfL = 3.0f
        val halfW = 1.06f
        val floorY = 0.56f + bobY
        val roofY = 2.38f + bobY
        val winBottomY = 1.24f + bobY
        val winTopY = 2.08f + bobY
        val shellAlpha = if (overlay.xRayMode) 0.16f else 0.94f

        // 1. Undercarriage chassis slab
        addBox(
            quads,
            -halfL + 0.08f, floorY - 0.16f, -halfW + 0.06f,
            halfL - 0.08f, floorY, halfW - 0.06f,
            Color(0xFF334139),
            stroke = Color(0xFF233029)
        )

        // 2. Interior Passenger Load Zones (3 segments along bus length)
        if (overlay.showLoad || overlay.xRayMode) {
            val occRatio = (packet.load.passengers.toFloat() / packet.load.maxCapacity.coerceAtLeast(1)).coerceIn(0f, 1.3f)
            val zoneColorBase = when {
                packet.load.status == "overloaded" || occRatio >= 1f -> StatusCritical
                packet.load.status == "near_capacity" || occRatio >= 0.78f -> StatusWarning
                else -> BatteryEmerald
            }
            val zoneOffsets = listOf(
                Triple(-2.7f, -0.95f, (occRatio * 0.85f).coerceIn(0.15f, 1f)),
                Triple(-0.85f, 0.85f, (occRatio * 1.05f).coerceIn(0.2f, 1f)),
                Triple(0.95f, 2.65f, (occRatio * 0.95f).coerceIn(0.15f, 1f))
            )
            zoneOffsets.forEach { (x0, x1, fillFactor) ->
                val zAlpha = if (overlay.xRayMode) 0.34f + fillFactor * 0.25f else 0.18f
                val zoneColor = lerp(BatteryEmerald, zoneColorBase, ((occRatio - 0.4f) / 0.6f).coerceIn(0f, 1f))
                    .copy(alpha = zAlpha)
                addBox(
                    quads,
                    x0, floorY + 0.06f, -halfW + 0.22f,
                    x1, floorY + 0.38f + fillFactor * 0.42f, halfW - 0.22f,
                    zoneColor,
                    stroke = zoneColorBase.copy(alpha = if (overlay.xRayMode) 0.75f else 0.25f),
                    emissive = true
                )
            }
        }

        // 3. Interior Piezoelectric Floor Tiles (2 rows x 5 cols pulsing cyan on footsteps!)
        if (overlay.showPiezo || overlay.xRayMode) {
            val piezoBasePower = (packet.piezo.powerW.toFloat() / 2.2f).coerceIn(0.2f, 1f)
            for (col in 0 until 5) {
                val tx0 = -2.35f + col * 0.96f
                val tx1 = tx0 + 0.82f
                val wave = 0.5f + 0.5f * sin(simTimeSec * 7f - col * 0.9f)
                val tileGlow = (0.35f * piezoBasePower + 0.65f * pulseStrength * wave).coerceIn(0.18f, 1f)
                val tileColor = lerp(Color(0xFFBBF7D0), PiezoCyan, tileGlow)
                    .copy(alpha = if (overlay.xRayMode) 0.92f else 0.85f)
                for (row in 0 until 2) {
                    val tz0 = if (row == 0) -0.62f else 0.08f
                    val tz1 = if (row == 0) -0.08f else 0.62f
                    quads.add(
                        Quad3D(
                            Vec3(tx0, floorY + 0.03f, tz0),
                            Vec3(tx1, floorY + 0.03f, tz0),
                            Vec3(tx1, floorY + 0.03f, tz1),
                            Vec3(tx0, floorY + 0.03f, tz1),
                            color = tileColor,
                            strokeColor = PiezoCyan.copy(alpha = 0.9f),
                            strokeWidth = if (pulseStrength > 0.25f) 2.2f else 1.0f,
                            emissive = true
                        )
                    )
                }
            }
        }

        // 4. Onboard Battery Pack Rack (mounted rear-left side / undercarriage bay)
        if (overlay.showBattery) {
            val soc = (packet.battery.socPct / 100f).coerceIn(0f, 1f)
            val battColor = when {
                packet.battery.tempC >= 42.0 || soc <= 0.2f -> StatusCritical
                soc <= 0.4f -> StatusWarning
                else -> BatteryEmerald
            }
            // Battery housing
            addBox(
                quads,
                -2.6f, floorY + 0.08f, -0.78f,
                -1.25f, floorY + 0.68f, -0.12f,
                Color(0xFFDCEEE2).copy(alpha = if (overlay.xRayMode) 0.95f else 0.85f),
                stroke = battColor.copy(alpha = 0.75f)
            )
            // Segmented SoC cells visible on outer left flank and X-ray
            val numCells = 5
            val filledCells = (soc * numCells + 0.35f).toInt().coerceIn(1, numCells)
            for (i in 0 until numCells) {
                val cx0 = -2.48f + i * 0.23f
                val cx1 = cx0 + 0.17f
                val active = i < filledCells
                val cellColor = if (active) battColor else Color(0xFFD1DDD5)
                quads.add(
                    Quad3D(
                        Vec3(cx0, floorY - 0.13f, halfW + 0.02f),
                        Vec3(cx1, floorY - 0.13f, halfW + 0.02f),
                        Vec3(cx1, floorY + 0.04f, halfW + 0.02f),
                        Vec3(cx0, floorY + 0.04f, halfW + 0.02f),
                        color = cellColor.copy(alpha = 0.95f),
                        strokeColor = if (active) battColor else Color(0xFFA9BFB0),
                        emissive = active
                    )
                )
                quads.add(
                    Quad3D(
                        Vec3(cx0, floorY - 0.13f, -halfW - 0.02f),
                        Vec3(cx1, floorY - 0.13f, -halfW - 0.02f),
                        Vec3(cx1, floorY + 0.04f, -halfW - 0.02f),
                        Vec3(cx0, floorY + 0.04f, -halfW - 0.02f),
                        color = cellColor.copy(alpha = 0.95f),
                        strokeColor = if (active) battColor else Color(0xFFA9BFB0),
                        emissive = active
                    )
                )
            }
        }

        // 5. Outer Bus Body Shell (crisp eco-white body with forest-green livery stripe)
        val bodyColor = Color(0xFFFFFFFF).copy(alpha = shellAlpha)
        val bodyStroke = if (overlay.xRayMode) PiezoCyan.copy(alpha = 0.55f) else Color(0xFFB7CBBF)
        val stripeColor = PiezoCyan.copy(alpha = if (overlay.xRayMode) 0.45f else 0.95f)

        // Lower body skirt
        addBox(
            quads,
            -halfL, floorY, -halfW,
            halfL, winBottomY, halfW,
            bodyColor,
            stroke = bodyStroke
        )

        // Side eco-green livery stripes
        quads.add(
            Quad3D(
                Vec3(-halfL + 0.08f, floorY + 0.18f, halfW + 0.015f),
                Vec3(halfL - 0.08f, floorY + 0.18f, halfW + 0.015f),
                Vec3(halfL - 0.08f, floorY + 0.28f, halfW + 0.015f),
                Vec3(-halfL + 0.08f, floorY + 0.28f, halfW + 0.015f),
                color = stripeColor, emissive = true
            )
        )
        quads.add(
            Quad3D(
                Vec3(-halfL + 0.08f, floorY + 0.18f, -halfW - 0.015f),
                Vec3(halfL - 0.08f, floorY + 0.18f, -halfW - 0.015f),
                Vec3(halfL - 0.08f, floorY + 0.28f, -halfW - 0.015f),
                Vec3(-halfL + 0.08f, floorY + 0.28f, -halfW - 0.015f),
                color = stripeColor, emissive = true
            )
        )

        // Upper cabin tinted glass band
        val glassColor = Color(0xFF9EC3B5).copy(alpha = if (overlay.xRayMode) 0.14f else 0.46f)
        val glassStroke = Color(0xFF4F7D6A).copy(alpha = if (overlay.xRayMode) 0.35f else 0.72f)
        addBox(
            quads,
            -halfL + 0.02f, winBottomY, -halfW + 0.02f,
            halfL - 0.02f, winTopY, halfW - 0.02f,
            glassColor,
            stroke = glassStroke
        )

        // Roof cap
        addBox(
            quads,
            -halfL, winTopY, -halfW,
            halfL, roofY, halfW,
            Color(0xFFF3F8F5).copy(alpha = if (overlay.xRayMode) 0.20f else 0.98f),
            stroke = bodyStroke
        )

        // Front Windshield Highlight & Headlights (+X is front)
        quads.add(
            Quad3D(
                Vec3(halfL + 0.02f, floorY + 0.75f, -0.88f),
                Vec3(halfL + 0.02f, floorY + 0.75f, 0.88f),
                Vec3(halfL + 0.02f, winTopY - 0.04f, 0.88f),
                Vec3(halfL + 0.02f, winTopY - 0.04f, -0.88f),
                color = Color(0xFF6BA696).copy(alpha = if (overlay.xRayMode) 0.18f else 0.52f),
                strokeColor = Color(0xFF335C4C).copy(alpha = 0.75f),
                emissive = true
            )
        )
        // LED Headlights
        val headlightColor = Color(0xFFFEF08A)
        quads.add(
            Quad3D(
                Vec3(halfL + 0.025f, floorY + 0.22f, -0.88f),
                Vec3(halfL + 0.025f, floorY + 0.22f, -0.52f),
                Vec3(halfL + 0.025f, floorY + 0.36f, -0.52f),
                Vec3(halfL + 0.025f, floorY + 0.36f, -0.88f),
                color = headlightColor, strokeColor = Color(0xFFD97706), emissive = true
            )
        )
        quads.add(
            Quad3D(
                Vec3(halfL + 0.025f, floorY + 0.22f, 0.52f),
                Vec3(halfL + 0.025f, floorY + 0.22f, 0.88f),
                Vec3(halfL + 0.025f, floorY + 0.36f, 0.88f),
                Vec3(halfL + 0.025f, floorY + 0.36f, 0.52f),
                color = headlightColor, strokeColor = Color(0xFFD97706), emissive = true
            )
        )
        // Rear LED Taillights (-X is rear)
        quads.add(
            Quad3D(
                Vec3(-halfL - 0.025f, floorY + 0.26f, -0.90f),
                Vec3(-halfL - 0.025f, floorY + 0.26f, -0.58f),
                Vec3(-halfL - 0.025f, floorY + 0.42f, -0.58f),
                Vec3(-halfL - 0.025f, floorY + 0.42f, -0.90f),
                color = StatusCritical, emissive = true
            )
        )
        quads.add(
            Quad3D(
                Vec3(-halfL - 0.025f, floorY + 0.26f, 0.58f),
                Vec3(-halfL - 0.025f, floorY + 0.26f, 0.90f),
                Vec3(-halfL - 0.025f, floorY + 0.42f, 0.90f),
                Vec3(-halfL - 0.025f, floorY + 0.42f, 0.58f),
                color = StatusCritical, emissive = true
            )
        )

        // 6. Roof Solar Array (8 PV panels shifting intensity with solar wattage!)
        if (overlay.showSolar) {
            val solarNorm = (packet.solar.powerW.toFloat() / 36f).coerceIn(0.15f, 1.0f)
            val shimmer = 0.5f + 0.5f * sin(simTimeSec * 2.5f)
            val panelColor = lerp(
                Color(0xFF423015),
                SolarAmber,
                (solarNorm * 0.85f + shimmer * 0.15f * solarNorm).coerceIn(0.15f, 1f)
            )
            for (col in 0 until 4) {
                val px0 = -2.42f + col * 1.24f
                val px1 = px0 + 1.08f
                for (row in 0 until 2) {
                    val pz0 = if (row == 0) -0.82f else 0.08f
                    val pz1 = if (row == 0) -0.08f else 0.82f
                    quads.add(
                        Quad3D(
                            Vec3(px0, roofY + 0.05f, pz0),
                            Vec3(px1, roofY + 0.05f, pz0),
                            Vec3(px1, roofY + 0.05f, pz1),
                            Vec3(px0, roofY + 0.05f, pz1),
                            color = panelColor.copy(alpha = 0.96f),
                            strokeColor = Color(0xFFFFE082).copy(alpha = 0.55f + 0.4f * solarNorm),
                            strokeWidth = 1.6f,
                            emissive = true
                        )
                    )
                }
            }
        }

        // 7. Four Rotating 3D Wheels
        val wheelPositions = listOf(
            Vec3(1.85f, 0.46f, halfW + 0.04f),
            Vec3(1.85f, 0.46f, -halfW - 0.04f),
            Vec3(-1.82f, 0.46f, halfW + 0.04f),
            Vec3(-1.82f, 0.46f, -halfW - 0.04f)
        )
        wheelPositions.forEach { center ->
            addWheel(quads, center, radius = 0.45f, width = 0.24f, angleRad = wheelAngleRad)
        }

        // Painter's depth sorting & Lambertian shading
        val lightDir = Vec3(0.42f, 0.82f, 0.38f).normalized()
        data class ProjectedQuad(val depth: Float, val path: Path, val fill: Color, val stroke: Color?, val strokeW: Float)

        val projected = quads.mapNotNull { q ->
            val c0 = toCam(q.p0)
            val c1 = toCam(q.p1)
            val c2 = toCam(q.p2)
            val c3 = toCam(q.p3)
            val avgZ = (c0.z + c1.z + c2.z + c3.z) * 0.25f
            if (avgZ < 0.8f) return@mapNotNull null

            val s0 = project(c0)
            val s1 = project(c1)
            val s2 = project(c2)
            val s3 = project(c3)

            val fill = if (q.emissive) {
                q.color
            } else {
                val n = (q.p1 - q.p0).cross(q.p2 - q.p0).normalized()
                val lambert = abs(n.dot(lightDir)).coerceIn(0f, 1f)
                val shade = 0.56f + 0.44f * lambert
                Color(
                    red = (q.color.red * shade).coerceIn(0f, 1f),
                    green = (q.color.green * shade).coerceIn(0f, 1f),
                    blue = (q.color.blue * shade).coerceIn(0f, 1f),
                    alpha = q.color.alpha
                )
            }

            val path = Path().apply {
                moveTo(s0.x, s0.y)
                lineTo(s1.x, s1.y)
                lineTo(s2.x, s2.y)
                lineTo(s3.x, s3.y)
                close()
            }
            ProjectedQuad(avgZ, path, fill, q.strokeColor, q.strokeWidth)
        }.sortedByDescending { it.depth }

        projected.forEach { pq ->
            drawPath(path = pq.path, color = pq.fill)
            if (pq.stroke != null) {
                drawPath(path = pq.path, color = pq.stroke, style = Stroke(width = pq.strokeW))
            }
        }
    }
}

private fun DrawScope.drawGroundGrid(
    speedKmh: Float,
    simTimeSec: Float,
    toCam: (Vec3) -> Vec3,
    project: (Vec3) -> Offset
) {
    val gridColor = Color(0xFFBBD0C1).copy(alpha = 0.65f)
    val scroll = (simTimeSec * speedKmh * 0.11f) % 1.0f
    // Longitudinal lines
    for (i in -4..4) {
        val z = i * 1.1f
        val p1 = project(toCam(Vec3(-5.5f, 0f, z)))
        val p2 = project(toCam(Vec3(5.5f, 0f, z)))
        drawLine(gridColor, p1, p2, strokeWidth = if (i == 0) 2f else 1f, cap = StrokeCap.Round)
    }
    // Cross lines scrolling opposite to bus motion
    for (i in -5..5) {
        val x = i * 1.0f - scroll
        val p1 = project(toCam(Vec3(x, 0f, -4.4f)))
        val p2 = project(toCam(Vec3(x, 0f, 4.4f)))
        drawLine(gridColor.copy(alpha = 0.45f), p1, p2, strokeWidth = 1f)
    }
}

private fun addBox(
    list: MutableList<Quad3D>,
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    color: Color,
    stroke: Color? = null,
    emissive: Boolean = false
) {
    val p000 = Vec3(x0, y0, z0)
    val p100 = Vec3(x1, y0, z0)
    val p110 = Vec3(x1, y1, z0)
    val p010 = Vec3(x0, y1, z0)
    val p001 = Vec3(x0, y0, z1)
    val p101 = Vec3(x1, y0, z1)
    val p111 = Vec3(x1, y1, z1)
    val p011 = Vec3(x0, y1, z1)

    list.add(Quad3D(p000, p100, p110, p010, color, stroke, emissive = emissive)) // -Z
    list.add(Quad3D(p001, p101, p111, p011, color, stroke, emissive = emissive)) // +Z
    list.add(Quad3D(p000, p001, p011, p010, color, stroke, emissive = emissive)) // -X rear
    list.add(Quad3D(p100, p101, p111, p110, color, stroke, emissive = emissive)) // +X front
    list.add(Quad3D(p010, p110, p111, p011, color, stroke, emissive = emissive)) // +Y top
    list.add(Quad3D(p000, p100, p101, p001, color, stroke, emissive = emissive)) // -Y bottom
}

private fun addWheel(
    list: MutableList<Quad3D>,
    center: Vec3,
    radius: Float,
    width: Float,
    angleRad: Float
) {
    val segments = 8
    val halfW = width * 0.5f
    val tireColor = Color(0xFF26302B)
    val rimColor = Color(0xFFE5EFE8)

    for (i in 0 until segments) {
        val a0 = angleRad + i * (2f * PI.toFloat() / segments)
        val a1 = angleRad + (i + 1) * (2f * PI.toFloat() / segments)
        val x0 = center.x + cos(a0) * radius
        val y0 = center.y + sin(a0) * radius
        val x1 = center.x + cos(a1) * radius
        val y1 = center.y + sin(a1) * radius

        // Tire tread quad
        list.add(
            Quad3D(
                Vec3(x0, y0, center.z - halfW),
                Vec3(x1, y1, center.z - halfW),
                Vec3(x1, y1, center.z + halfW),
                Vec3(x0, y0, center.z + halfW),
                color = tireColor,
                strokeColor = Color(0xFF3E4D45),
                strokeWidth = 1f
            )
        )

        // Spoke marker on outer face to make wheel spin clearly readable
        val innerR = radius * 0.5f
        val zOuter = if (center.z > 0) center.z + halfW else center.z - halfW
        val spokeColor = if (i % 2 == 0) PiezoCyan else rimColor
        list.add(
            Quad3D(
                Vec3(center.x + cos(a0) * innerR, center.y + sin(a0) * innerR, zOuter),
                Vec3(center.x + cos(a1) * innerR, center.y + sin(a1) * innerR, zOuter),
                Vec3(x1, y1, zOuter),
                Vec3(x0, y0, zOuter),
                color = spokeColor,
                strokeColor = Color(0xFF43594C),
                emissive = i % 2 != 0
            )
        )
    }
}
