package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyProfileEntity
import com.example.ui.DiagnosticsState
import com.example.ui.theme.KianaTheme
import com.example.vpn.TunnelRuntimeStatus
import com.example.vpn.TunnelState
import kotlinx.coroutines.delay

private val Sunset = Brush.linearGradient(listOf(Color(0xFFFF8A2A), Color(0xFFFF2E63)))
private val Mint = Color(0xFF1FC99A)

@Composable
fun HomeScreen(
    activeProfile: ProxyProfileEntity?,
    profileCount: Int,
    tunnelStatus: TunnelRuntimeStatus,
    diagnostics: DiagnosticsState,
    onToggleConnect: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onPasteImport: () -> Unit,
    onPingActive: () -> Unit,
    onPingAll: () -> Unit,
    onCheckIp: () -> Unit,
    onOpenSubs: () -> Unit,
    onOpenTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val connected = tunnelStatus.state == TunnelState.CONNECTED_NATIVE
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(connected, tunnelStatus.connectedSinceMs) {
        val since = tunnelStatus.connectedSinceMs
        elapsed = 0L
        while (connected && since != null) {
            elapsed = (System.currentTimeMillis() - since) / 1000
            delay(1000)
        }
    }
    val title = when (tunnelStatus.state) {
        TunnelState.CONNECTED_NATIVE -> "وصل هستید"
        TunnelState.CONNECTING -> "در حال اتصال…"
        TunnelState.TUN_READY_NO_CORE -> "هسته در دسترس نیست"
        TunnelState.ERROR -> "اتصال ناموفق"
        TunnelState.DISCONNECTED -> "وصل نیستید"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("کیانا", fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("$profileCount کانفیگ آماده", fontSize = 13.sp, color = KianaTheme.colors.textSecondary)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Sunset).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(
                        activeProfile?.remark ?: "سروری انتخاب نشده",
                        color = Color.White, maxLines = 1,
                        modifier = Modifier.clickable(onClick = onOpenServers).padding(vertical = 8.dp)
                    )
                    Text(
                        "%02d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60),
                        color = Color.White, fontSize = 30.sp
                    )
                }
                Box(
                    Modifier.size(128.dp).border(2.dp, Color.White.copy(alpha = .3f), CircleShape).padding(14.dp)
                        .clip(CircleShape).background(Color.White)
                        .clickable(onClick = onToggleConnect).testTag("home_connect_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PowerSettingsNew,
                        contentDescription = if (connected) "قطع اتصال" else "اتصال",
                        tint = if (connected) Color(0xFFFF4B45) else Color(0xFF80776B),
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
        }
        if (tunnelStatus.lastMessage.isNotBlank() &&
            (tunnelStatus.state == TunnelState.ERROR || tunnelStatus.state == TunnelState.TUN_READY_NO_CORE)
        ) {
            item { Text(tunnelStatus.lastMessage, color = KianaTheme.colors.danger, fontSize = 13.sp) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpeedTile("دانلود ↓", diagnostics.currentRxSpeed, diagnostics.speedHistory.map { it.rxBytesPerSec }, Mint, Modifier.weight(1f))
                SpeedTile("آپلود ↑", diagnostics.currentTxSpeed, diagnostics.speedHistory.map { it.txBytesPerSec }, Color(0xFF8B6CFF), Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Modifier.weight(1.7f).fillMaxHeight()) {
                    Text("مصرف این اتصال", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(size(diagnostics.sessionRxBytes + diagnostics.sessionTxBytes), fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(
                        diagnostics.ipInfo?.let { "${it.ip}  ${it.countryCode}" }
                            ?: diagnostics.ipError
                            ?: if (diagnostics.isCheckingIp) "در حال بررسی…" else "نمایش IP من",
                        fontSize = 12.sp, color = KianaTheme.colors.textSecondary,
                        modifier = Modifier.clickable(onClick = onCheckIp).padding(vertical = 6.dp).testTag("check_ip_button")
                    )
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(Mint)
                        .clickable(onClick = onPingActive).padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val dark = Color(0xFF073A2B)
                    Text("پینگ", color = dark, fontWeight = FontWeight.Bold)
                    Text(activeProfile?.latencyMs?.takeIf { it > 0 }?.toString() ?: "—", color = dark, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    Text("لمس برای تست", color = dark, fontSize = 11.sp)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quick("اسکن QR", Icons.Rounded.QrCodeScanner, Color(0xFF8B6CFF), "home_qr_button", onOpenQrScanner)
                    Quick("چسباندن", Icons.Rounded.ContentPaste, Color(0xFF3B82F6), "home_paste_button", onPasteImport)
                    Quick("افزودن", Icons.Rounded.Add, Mint, "home_add_button", onOpenImport)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quick("تست همه", Icons.Rounded.Bolt, Color(0xFFF5A400), "home_ping_all_button", onPingAll)
                    Quick("اشتراک‌ها", Icons.Rounded.CloudSync, Color(0xFFFF5A5F), "home_subs_button", onOpenSubs)
                    Quick("ابزارها", Icons.Rounded.Tune, Color(0xFFE5487A), "home_tools_button", onOpenTools)
                }
            }
        }
    }
}

private fun size(b: Long): String = when {
    b >= 1L shl 30 -> "%.2f GB".format(b / 1073741824.0)
    b >= 1L shl 20 -> "%.1f MB".format(b / 1048576.0)
    else -> "${b / 1024} KB"
}

@Composable
private fun Tile(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = KianaTheme.colors.cardBase, shadowElevation = 3.dp) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

@Composable
private fun SpeedTile(label: String, now: Long, history: List<Long>, color: Color, modifier: Modifier) {
    Tile(modifier) {
        Text(label, fontSize = 13.sp, color = KianaTheme.colors.textSecondary)
        Text("${size(now)}/s", fontSize = 20.sp, fontWeight = FontWeight.Black)
        Canvas(Modifier.fillMaxWidth().height(36.dp)) {
            val points = history.takeLast(30)
            if (points.size > 1) {
                val max = points.max().coerceAtLeast(1L).toFloat()
                val path = Path()
                points.forEachIndexed { i, v ->
                    val x = size.width * i / (points.size - 1)
                    val y = size.height * (1f - v / max * .9f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = Stroke(3.dp.toPx()))
            }
        }
    }
}

@Composable
private fun RowScope.Quick(label: String, icon: ImageVector, color: Color, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.weight(1f).testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = KianaTheme.colors.cardBase,
        shadowElevation = 3.dp
    ) {
        Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = color)
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
