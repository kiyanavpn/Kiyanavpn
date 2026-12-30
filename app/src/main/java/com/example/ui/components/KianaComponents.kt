package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyProtocol
import com.example.ui.TrafficRateSample
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KianaTheme
import com.example.ui.theme.ProtoGeneric
import com.example.ui.theme.ProtoHysteria
import com.example.ui.theme.ProtoShadowsocks
import com.example.ui.theme.ProtoTrojan
import com.example.ui.theme.ProtoVless
import com.example.ui.theme.ProtoVmess
import com.example.ui.theme.ProtoWireGuard

@Composable
fun KianaGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = KianaTheme.colors.rim,
    cornerRadius: Dp = 20.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val kc = KianaTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        kc.cardElevated.copy(alpha = 0.88f),
                        kc.cardBase.copy(alpha = 0.94f)
                    )
                )
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.85f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontFamily: FontFamily = JetBrainsMonoFamily,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
            style = LocalTextStyle.current
        )
    }
}

@Composable
fun protocolColor(protocol: ProxyProtocol): Color {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    return if (isLight) {
        when (protocol) {
            ProxyProtocol.VLESS -> Color(0xFF007A60)
            ProxyProtocol.VMESS -> Color(0xFF006B86)
            ProxyProtocol.TROJAN -> Color(0xFF8C5A00)
            ProxyProtocol.SHADOWSOCKS -> Color(0xFF6A45A0)
            ProxyProtocol.WIREGUARD -> Color(0xFF007A3D)
            ProxyProtocol.HYSTERIA2 -> Color(0xFFA64222)
            ProxyProtocol.SOCKS, ProxyProtocol.HTTP -> Color(0xFF52645C)
        }
    } else {
        when (protocol) {
            ProxyProtocol.VLESS -> ProtoVless
            ProxyProtocol.VMESS -> ProtoVmess
            ProxyProtocol.TROJAN -> ProtoTrojan
            ProxyProtocol.SHADOWSOCKS -> ProtoShadowsocks
            ProxyProtocol.WIREGUARD -> ProtoWireGuard
            ProxyProtocol.HYSTERIA2 -> ProtoHysteria
            ProxyProtocol.SOCKS, ProxyProtocol.HTTP -> ProtoGeneric
        }
    }
}

@Composable
fun MicroTag(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.34f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        LtrText(
            text = label.uppercase(),
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = JetBrainsMonoFamily
        )
    }
}

@Composable
fun LatencyPill(
    latencyMs: Int?,
    modifier: Modifier = Modifier,
    method: String = ""
) {
    val kc = KianaTheme.colors
    val color = when {
        latencyMs == null -> kc.textMuted
        latencyMs < 140 -> kc.accent
        latencyMs < 280 -> kc.gold
        else -> kc.danger
    }
    val label = when {
        latencyMs != null && method.isNotBlank() -> "$latencyMs ms · $method"
        latencyMs != null -> "$latencyMs ms"
        method.isNotBlank() -> "TIMEOUT · $method"
        else -> "—"
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.32f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        LtrText(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = JetBrainsMonoFamily
        )
    }
}

@Composable
fun LiveTrafficSparkline(
    samples: List<TrafficRateSample>,
    modifier: Modifier = Modifier
) {
    val kc = KianaTheme.colors
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        val w = size.width
        val h = size.height
        val gridColor = kc.rim.copy(alpha = 0.4f)
        drawLine(gridColor, Offset(0f, h * 0.33f), Offset(w, h * 0.33f), 1f)
        drawLine(gridColor, Offset(0f, h * 0.66f), Offset(w, h * 0.66f), 1f)

        if (samples.size < 2) {
            drawLine(
                color = kc.accent.copy(alpha = 0.35f),
                start = Offset(0f, h - 4f),
                end = Offset(w, h - 4f),
                strokeWidth = 2f
            )
            return@Canvas
        }

        val maxVal = samples.maxOf { maxOf(it.rxBytesPerSec, it.txBytesPerSec) }
            .coerceAtLeast(1024L).toFloat()
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        // Download area + line
        val rxPath = Path()
        val rxFill = Path()
        samples.forEachIndexed { i, s ->
            val x = i * stepX
            val y = h - 4f - (s.rxBytesPerSec / maxVal) * (h - 10f)
            if (i == 0) {
                rxPath.moveTo(x, y)
                rxFill.moveTo(x, h)
                rxFill.lineTo(x, y)
            } else {
                rxPath.lineTo(x, y)
                rxFill.lineTo(x, y)
            }
        }
        rxFill.lineTo(w, h)
        rxFill.close()
        drawPath(
            path = rxFill,
            brush = Brush.verticalGradient(
                listOf(kc.accent.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = rxPath,
            color = kc.accent,
            style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Upload line
        val txPath = Path()
        samples.forEachIndexed { i, s ->
            val x = i * stepX
            val y = h - 4f - (s.txBytesPerSec / maxVal) * (h - 10f)
            if (i == 0) txPath.moveTo(x, y) else txPath.lineTo(x, y)
        }
        drawPath(
            path = txPath,
            color = kc.cyan.copy(alpha = 0.85f),
            style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun EmptyHintCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val kc = KianaTheme.colors
    KianaGlassCard(modifier = modifier, contentPadding = 22.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = kc.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = kc.textSecondary,
                modifier = Modifier.padding(top = 6.dp)
            )
            if (action != null) {
                Box(modifier = Modifier.padding(top = 14.dp)) {
                    action()
                }
            }
        }
    }
}
