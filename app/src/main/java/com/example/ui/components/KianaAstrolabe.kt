package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FormatUtils
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KianaTheme
import com.example.vpn.TunnelState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun KianaAstrolabe(
    state: TunnelState,
    elapsedMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kc = KianaTheme.colors
    val haptics = LocalHapticFeedback.current

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            TunnelState.CONNECTED_NATIVE -> kc.accent
            TunnelState.TUN_READY_NO_CORE -> kc.gold
            TunnelState.CONNECTING -> kc.gold
            TunnelState.ERROR -> kc.danger
            TunnelState.DISCONNECTED -> kc.rimBright
        },
        animationSpec = tween(420),
        label = "astrolabe_primary"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            TunnelState.CONNECTED_NATIVE -> kc.cyan
            TunnelState.TUN_READY_NO_CORE -> kc.accent
            TunnelState.CONNECTING -> kc.accent
            TunnelState.ERROR -> kc.danger
            TunnelState.DISCONNECTED -> kc.gold
        },
        animationSpec = tween(420),
        label = "astrolabe_secondary"
    )

    val infinite = rememberInfiniteTransition(label = "astrolabe_motion")
    val slowOrbit by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    TunnelState.CONNECTING -> 3200
                    TunnelState.CONNECTED_NATIVE -> 18000
                    TunnelState.TUN_READY_NO_CORE -> 22000
                    else -> 46000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_orbit"
    )

    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == TunnelState.CONNECTED_NATIVE) 1900 else 3000,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val radarAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier.size(258.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Ambient radial halo
            val haloAlpha = when (state) {
                TunnelState.CONNECTED_NATIVE -> 0.24f * pulse
                TunnelState.TUN_READY_NO_CORE, TunnelState.CONNECTING -> 0.16f * pulse
                TunnelState.ERROR -> 0.16f
                TunnelState.DISCONNECTED -> 0.08f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = haloAlpha), Color.Transparent),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Outer precision compass degree ring (72 ticks)
            val tickOuterR = maxR * 0.96f
            for (i in 0 until 72) {
                val angleRad = (i * 5.0) * PI / 180.0
                val isMajor = i % 9 == 0
                val isMid = i % 3 == 0
                val innerRatio = when {
                    isMajor -> 0.87f
                    isMid -> 0.91f
                    else -> 0.935f
                }
                val start = Offset(
                    center.x + (cos(angleRad) * maxR * innerRatio).toFloat(),
                    center.y + (sin(angleRad) * maxR * innerRatio).toFloat()
                )
                val end = Offset(
                    center.x + (cos(angleRad) * tickOuterR).toFloat(),
                    center.y + (sin(angleRad) * tickOuterR).toFloat()
                )
                drawLine(
                    color = when {
                        isMajor -> secondaryColor.copy(alpha = 0.72f)
                        isMid -> primaryColor.copy(alpha = 0.36f)
                        else -> kc.rim.copy(alpha = 0.65f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.2f else 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Rotating segmented astrolabe orbital arc
            val orbitR = maxR * 0.81f
            rotate(degrees = slowOrbit, pivot = center) {
                val arcTopLeft = Offset(center.x - orbitR, center.y - orbitR)
                val arcSize = Size(orbitR * 2f, orbitR * 2f)
                listOf(0f, 120f, 240f).forEachIndexed { idx, startAngle ->
                    drawArc(
                        color = if (idx == 0) primaryColor.copy(alpha = 0.88f)
                        else secondaryColor.copy(alpha = 0.32f),
                        startAngle = startAngle,
                        sweepAngle = if (idx == 0) 76f else 54f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                }
                // Orbital beacon node
                drawCircle(
                    color = primaryColor,
                    radius = 5.5f,
                    center = Offset(center.x + orbitR, center.y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 2.2f,
                    center = Offset(center.x + orbitR, center.y)
                )
            }

            // Connecting / Active subtle radar sweep
            if (state == TunnelState.CONNECTING || state == TunnelState.CONNECTED_NATIVE) {
                val sweepR = maxR * 0.72f
                rotate(degrees = radarAngle, pivot = center) {
                    drawArc(
                        color = primaryColor.copy(alpha = if (state == TunnelState.CONNECTING) 0.55f else 0.22f),
                        startAngle = 0f,
                        sweepAngle = 68f,
                        useCenter = false,
                        topLeft = Offset(center.x - sweepR, center.y - sweepR),
                        size = Size(sweepR * 2f, sweepR * 2f),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating 8-point Persian Shamsa geometric aperture
            rotate(degrees = -slowOrbit * 0.45f, pivot = center) {
                val starR = maxR * 0.67f
                val innerR = maxR * 0.57f
                val path = Path()
                for (i in 0 until 16) {
                    val r = if (i % 2 == 0) starR else innerR
                    val rad = (i * 22.5) * PI / 180.0
                    val x = center.x + (cos(rad) * r).toFloat()
                    val y = center.y + (sin(rad) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(
                    path = path,
                    color = primaryColor.copy(
                        alpha = if (state == TunnelState.DISCONNECTED) 0.28f else 0.58f
                    ),
                    style = Stroke(width = 1.6f)
                )
            }

            // Core Obsidian Medallion
            val coreR = maxR * 0.54f
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        kc.cardElevated,
                        kc.cardBase
                    ),
                    startY = center.y - coreR,
                    endY = center.y + coreR
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(
                    alpha = if (state == TunnelState.DISCONNECTED) 0.55f else 0.92f
                ),
                radius = coreR,
                center = center,
                style = Stroke(width = 2.4f)
            )
            // Fine inner champagne ring
            drawCircle(
                color = secondaryColor.copy(alpha = 0.24f),
                radius = coreR * 0.87f,
                center = center,
                style = Stroke(width = 1f)
            )
        }

        // Tactile circular core button
        Box(
            modifier = Modifier
                .size(138.dp)
                .clip(CircleShape)
                .testTag("astrolabe_connect_button")
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = primaryColor)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = when (state) {
                        TunnelState.CONNECTED_NATIVE -> Icons.Rounded.Shield
                        TunnelState.TUN_READY_NO_CORE -> Icons.Rounded.Tune
                        TunnelState.CONNECTING -> Icons.Rounded.Sync
                        TunnelState.ERROR -> Icons.Rounded.PowerSettingsNew
                        TunnelState.DISCONNECTED -> Icons.Rounded.PowerSettingsNew
                    },
                    contentDescription = "دکمه اتصال کیانا VPN",
                    tint = when (state) {
                        TunnelState.DISCONNECTED -> kc.textPrimary
                        else -> primaryColor
                    },
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (state) {
                        TunnelState.CONNECTED_NATIVE -> "متصل"
                        TunnelState.TUN_READY_NO_CORE -> "آماده هسته"
                        TunnelState.CONNECTING -> "در حال بررسی"
                        TunnelState.ERROR -> "تلاش مجدد"
                        TunnelState.DISCONNECTED -> "اتصال"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = when (state) {
                        TunnelState.DISCONNECTED -> kc.textPrimary
                        else -> primaryColor
                    }
                )
                if (state == TunnelState.CONNECTED_NATIVE || state == TunnelState.TUN_READY_NO_CORE) {
                    Spacer(modifier = Modifier.height(2.dp))
                    LtrText(
                        text = FormatUtils.formatDuration(elapsedMs),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = kc.textSecondary
                    )
                }
            }
        }
    }
}
