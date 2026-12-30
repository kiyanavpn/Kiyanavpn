package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vpn.KianaVpnService
import com.example.vpn.TunnelState
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.launch

private class Ring(val code: String, val points: List<Pair<Float, Float>>)
private class World(val rings: List<Ring>, val centers: Map<String, Pair<Float, Float>>)

private fun flag(code: String): String =
    code.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

/** 3D-style globe connect button that turns to the exit country of the tunnel. */
@Composable
fun KianaGlobe(state: TunnelState, elapsedMs: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val world = remember {
        val rings = mutableListOf<Ring>()
        val centers = mutableMapOf<String, Pair<Float, Float>>()
        context.assets.open("world.txt").bufferedReader().forEachLine { line ->
            val p = line.split(" ")
            if (p[0] == "P") centers[p[1]] = p[2].toFloat() to p[3].toFloat()
            else rings += Ring(p[1], p.drop(2).map {
                val (x, y) = it.split(",")
                x.toFloat() to y.toFloat()
            })
        }
        World(rings, centers)
    }
    val status by KianaVpnService.runtimeStatus.collectAsState()
    val connected = state == TunnelState.CONNECTED_NATIVE
    val code = if (connected) status.countryCode else ""
    val lon = remember { Animatable(53f) }
    val lat = remember { Animatable(25f) }

    LaunchedEffect(state, code) {
        val target = world.centers[code]
        when {
            state == TunnelState.CONNECTING -> while (true) {
                lon.animateTo(lon.value + 360f, tween(2600, easing = LinearEasing))
            }
            target != null -> {
                // One extra turn, then stop exactly on the country.
                val delta = ((target.second - lon.value) % 360f + 360f) % 360f
                kotlinx.coroutines.coroutineScope {
                    val tilt = this
                    tilt.launchTilt(lat, target.first)
                    lon.animateTo(lon.value + 360f + delta, tween(2800, easing = FastOutSlowInEasing))
                }
            }
            else -> while (true) {
                lon.animateTo(lon.value + 360f, tween(45000, easing = LinearEasing))
            }
        }
    }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400)), label = "p"
    )
    val glow = when (state) {
        TunnelState.CONNECTED_NATIVE -> Color(0xFF2EF2C2)
        TunnelState.CONNECTING -> Color(0xFFFFC857)
        TunnelState.ERROR -> Color(0xFFFF5C72)
        else -> Color(0xFF4DA8FF)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(270.dp).clip(CircleShape).clickable(onClick = onClick)) {
            val r = size.minDimension / 2f * 0.84f
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.6f), Color.Transparent), center, r * 1.19f), r * 1.19f)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFF2B7FD0), Color(0xFF0C3566), Color(0xFF041025)),
                    Offset(center.x - r * 0.35f, center.y - r * 0.4f), r * 1.6f
                ), r
            )
            val lat0 = Math.toRadians(lat.value.toDouble())
            val sin0 = sin(lat0)
            val cos0 = cos(lat0)
            world.rings.forEach { ring ->
                val path = Path()
                var visible = false
                ring.points.forEachIndexed { i, (x, y) ->
                    val phi = Math.toRadians(y.toDouble())
                    val dl = Math.toRadians((x - lon.value).toDouble())
                    var px = cos(phi) * sin(dl)
                    var py = cos0 * sin(phi) - sin0 * cos(phi) * cos(dl)
                    if (sin0 * sin(phi) + cos0 * cos(phi) * cos(dl) > 0) visible = true
                    else {
                        // Points on the far side are pinned to the horizon.
                        val len = hypot(px, py).coerceAtLeast(1e-6)
                        px /= len
                        py /= len
                    }
                    val sx = center.x + (px * r).toFloat()
                    val sy = center.y - (py * r).toFloat()
                    if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                }
                if (visible) {
                    path.close()
                    drawPath(path, if (ring.code == code) Color(0xFFFFC857) else Color(0xFF2FBF8F))
                    drawPath(path, Color(0xAA062A33), style = Stroke(1f))
                }
            }
            // Night-side shading gives the sphere its depth.
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.Transparent, Color.Transparent, Color(0xCC000612)),
                    Offset(center.x - r * 0.3f, center.y - r * 0.3f), r * 1.45f
                ), r
            )
            drawCircle(glow, r, style = Stroke(2.dp.toPx()))
            val goal = world.centers[code]
            if (goal != null && !lon.isRunning && code != "IR") {
                fun vec(a: Float, o: Float): DoubleArray {
                    val p = Math.toRadians(a.toDouble())
                    val l = Math.toRadians((o - lon.value).toDouble())
                    val x = cos(p) * sin(l)
                    val y = sin(p)
                    val z = cos(p) * cos(l)
                    return doubleArrayOf(x, cos0 * y - sin0 * z, sin0 * y + cos0 * z)
                }
                val from = vec(32f, 53f)
                val to = vec(goal.first, goal.second)
                fun point(t: Float): Offset? {
                    val v = DoubleArray(3) { from[it] * (1 - t) + to[it] * t }
                    val len = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-6)
                    if (v[2] <= 0) return null
                    val lift = 1 + 0.12 * sin(Math.PI * t)
                    return Offset(
                        center.x + (v[0] / len * r * lift).toFloat(),
                        center.y - (v[1] / len * r * lift).toFloat()
                    )
                }
                for (i in 0 until 60) {
                    val a = point(i / 60f)
                    val b = point((i + 1) / 60f)
                    if (a != null && b != null) drawLine(Color(0xFFFFD27A), a, b, 2.5.dp.toPx(), StrokeCap.Round)
                }
                point(pulse)?.let { drawCircle(Color.White, 4.dp.toPx(), it) }
            }
            if (world.centers.containsKey(code) && !lon.isRunning) {
                drawCircle(Color.White.copy(alpha = 1f - pulse), 8.dp.toPx() + pulse * 22.dp.toPx(), style = Stroke(2.dp.toPx()))
                drawCircle(Color.White, 6.dp.toPx())
                drawCircle(Color(0xFFFF3B5C), 4.dp.toPx())
            }
        }
        val seconds = elapsedMs / 1000
        val label = when (state) {
            TunnelState.CONNECTED_NATIVE ->
                if (code.length == 2) "${flag(code)}  ${Locale("fa", code).getDisplayCountry(Locale("fa"))}" else "متصل"
            TunnelState.CONNECTING -> "در حال اتصال…"
            TunnelState.ERROR -> "تلاش مجدد"
            else -> "برای اتصال، کره را لمس کنید"
        }
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
        if (connected) Text(
            "%02d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchTilt(
    lat: Animatable<Float, AnimationVector1D>, target: Float
) {
    launch { lat.animateTo(target, tween(2800, easing = FastOutSlowInEasing)) }
}
