package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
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
import kotlin.random.Random

private val ConnectedColors = listOf(
    Color(0xFF7C4DFF), // violet
    Color(0xFF2196F3), // blue
    Color(0xFF00AFA0), // teal
    Color(0xFF2E9D50), // green
    Color(0xFFE0A000), // amber
    Color(0xFFE83E78), // rose
    Color(0xFF3949AB)  // indigo
)
private val DisconnectedRed = Color(0xFFD92D3A)
private val ConnectingAmber = Color(0xFFE58A16)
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
    onToggleDesign: () -> Unit,
    modifier: Modifier = Modifier
) {
    val connected = tunnelStatus.state == TunnelState.CONNECTED_NATIVE
    val connecting = tunnelStatus.state == TunnelState.CONNECTING ||
        tunnelStatus.state == TunnelState.TUN_READY_NO_CORE
    var connectedColor by remember { mutableStateOf(ConnectedColors.first()) }

    // Pick a fresh accent only after the service reports a real connected state.
    LaunchedEffect(connected) {
        if (connected) {
            val choices = ConnectedColors.filterNot { it == connectedColor }
            connectedColor = choices[Random.nextInt(choices.size)]
        }
    }

    val targetColor = when {
        connected -> connectedColor
        connecting -> ConnectingAmber
        else -> DisconnectedRed
    }
    val actionColor by animateColorAsState(targetColor, label = "connection-status-color")
    val cardBrush = Brush.linearGradient(
        listOf(actionColor, actionColor.copy(alpha = 0.82f), actionColor.copy(alpha = 0.96f))
    )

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
        TunnelState.CONNECTED_NATIVE -> "اتصال برقرار است"
        TunnelState.CONNECTING -> "در حال اتصال…"
        TunnelState.TUN_READY_NO_CORE -> "در حال آماده‌سازی هسته…"
        TunnelState.ERROR -> "اتصال ناموفق"
        TunnelState.DISCONNECTED -> "قطع اتصال"
    }
    val actionLabel = when {
        connected -> "برای قطع اتصال لمس کنید"
        connecting -> "لطفاً صبر کنید"
        else -> "برای اتصال لمس کنید"
    }
    val statusIcon = when {
        connected -> Icons.Rounded.Shield
        connecting -> Icons.Rounded.Sync
        else -> Icons.Rounded.PowerSettingsNew
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("کیانا", fontSize = 29.sp, fontWeight = FontWeight.Black)
                        Text("$profileCount کانفیگ آماده", fontSize = 13.sp, color = KianaTheme.colors.textSecondary)
                    }
                    Surface(onClick = onToggleDesign, shape = CircleShape, color = KianaTheme.colors.cardBase) {
                        Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = KianaTheme.colors.accent, modifier = Modifier.size(15.dp))
                            Text("لوکس", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(cardBrush)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(Color.White))
                            Text(
                                title,
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Text(
                            activeProfile?.remark ?: "سروری انتخاب نشده",
                            color = Color.White.copy(alpha = .92f),
                            maxLines = 1,
                            modifier = Modifier.clickable(onClick = onOpenServers).padding(vertical = 3.dp)
                        )
                        Text(
                            "%02d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60),
                            color = Color.White,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        Modifier.size(116.dp)
                            .border(2.dp, Color.White.copy(alpha = .42f), CircleShape)
                            .padding(9.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(
                                enabled = !connecting,
                                onClick = onToggleConnect
                            )
                            .testTag("home_connect_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            statusIcon,
                            contentDescription = if (connected) "قطع اتصال" else if (connecting) "در حال اتصال" else "اتصال",
                            tint = actionColor,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                }
                Surface(
                    color = Color.White.copy(alpha = .18f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            actionLabel,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        if (tunnelStatus.lastMessage.isNotBlank() &&
            (tunnelStatus.state == TunnelState.ERROR || tunnelStatus.state == TunnelState.TUN_READY_NO_CORE)
        ) {
            item {
                Text(
                    tunnelStatus.lastMessage,
                    color = KianaTheme.colors.danger,
                    fontSize = 13.sp
                )
            }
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
