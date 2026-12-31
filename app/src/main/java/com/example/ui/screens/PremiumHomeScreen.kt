package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyProfileEntity
import com.example.ui.DiagnosticsState
import com.example.vpn.TunnelRuntimeStatus
import com.example.vpn.TunnelState
import kotlinx.coroutines.delay

private val PremiumNight = Color(0xFF080B16)
private val PremiumPanel = Color(0xFF12182A)
private val PremiumMuted = Color(0xFF9AA7C2)
private val PremiumBlue = Color(0xFF55D6FF)
private val PremiumViolet = Color(0xFF9B7BFF)
private val PremiumMint = Color(0xFF42E0B8)

@Composable
fun PremiumHomeScreen(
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
    val status = when (tunnelStatus.state) {
        TunnelState.CONNECTED_NATIVE -> "SECURE CONNECTION ACTIVE"
        TunnelState.CONNECTING -> "CONNECTING"
        TunnelState.TUN_READY_NO_CORE -> "PREPARING ENGINE"
        TunnelState.ERROR -> "CONNECTION ERROR"
        TunnelState.DISCONNECTED -> "READY TO CONNECT"
    }
    val glow = if (connected) PremiumMint else if (connecting) Color(0xFFFFBD67) else PremiumViolet
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(connected, tunnelStatus.connectedSinceMs) {
        val since = tunnelStatus.connectedSinceMs
        elapsed = 0L
        while (connected && since != null) {
            elapsed = (System.currentTimeMillis() - since) / 1000
            delay(1000)
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF11182B), PremiumNight, Color(0xFF090D19))))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "KIANA",
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 5.sp,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        brush = Brush.linearGradient(listOf(Color(0xFFB69AFF), PremiumBlue, PremiumMint))
                    )
                )
                Text("BEYOND CONNECTION  ·  PREMIUM", color = PremiumMuted, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            }
            Surface(
                onClick = onToggleDesign,
                shape = CircleShape,
                color = Color.White.copy(alpha = .07f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .12f))
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = PremiumBlue, modifier = Modifier.size(16.dp))
                    Text("کلاسیک", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(32.dp),
            color = PremiumPanel.copy(alpha = .96f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .09f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PRIVATE NETWORK", color = PremiumMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text(status, color = if (connected) PremiumMint else Color.White,
                            fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Box(Modifier.size(9.dp).clip(CircleShape).background(glow))
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(218.dp)) {
                    Box(Modifier.size(208.dp).border(1.dp, glow.copy(alpha = .18f), CircleShape))
                    Box(Modifier.size(178.dp).border(1.dp, glow.copy(alpha = .28f), CircleShape))
                    Box(
                        Modifier.size(148.dp).clip(CircleShape)
                            .background(Brush.radialGradient(listOf(glow.copy(alpha = .22f), Color(0xFF1A2035), Color(0xFF101626))))
                            .border(1.5.dp, glow.copy(alpha = .8f), CircleShape)
                            .clickable(enabled = !connecting, onClick = onToggleConnect),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (connected) Icons.Rounded.Shield else if (connecting) Icons.Rounded.Sync else Icons.Rounded.PowerSettingsNew,
                            contentDescription = "تغییر وضعیت اتصال",
                            tint = glow,
                            modifier = Modifier.size(66.dp)
                        )
                    }
                }
                Text(
                    if (connected) "اتصال امن برقرار است" else if (connecting) "در حال اتصال…" else "برای اتصال لمس کنید",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
                Text(activeProfile?.remark ?: "ابتدا یک سرور انتخاب کنید", color = PremiumMuted, fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onOpenServers))
                Text("%02d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60),
                    color = PremiumBlue, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Surface(shape = RoundedCornerShape(50), color = glow.copy(alpha = .12f)) {
                    Text(
                        if (connecting) "PLEASE WAIT" else if (connected) "TAP TO DISCONNECT" else "TAP TO CONNECT",
                        Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        color = glow, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PremiumMetric("DOWNLOAD", premiumSize(diagnostics.currentRxSpeed) + "/s", PremiumBlue, Modifier.weight(1f))
            PremiumMetric("UPLOAD", premiumSize(diagnostics.currentTxSpeed) + "/s", PremiumViolet, Modifier.weight(1f))
            PremiumMetric("PING", activeProfile?.latencyMs?.takeIf { it > 0 }?.let { "$it ms" } ?: "—",
                PremiumMint, Modifier.weight(1f).clickable(onClick = onPingActive))
        }

        Surface(shape = RoundedCornerShape(24.dp), color = PremiumPanel,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .06f))) {
            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CURRENT SERVER", color = PremiumMuted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                    Text(activeProfile?.remark ?: "No server selected", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("$profileCount کانفیگ آماده", color = PremiumMuted, fontSize = 11.sp)
                }
                IconButton(onClick = onOpenServers) {
                    Icon(Icons.Rounded.ChevronRight, null, tint = PremiumBlue)
                }
            }
        }

        Text("QUICK ACCESS", color = PremiumMuted, fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PremiumAction("اسکن QR", Icons.Rounded.QrCodeScanner, onOpenQrScanner, Modifier.weight(1f))
            PremiumAction("افزودن", Icons.Rounded.Add, onOpenImport, Modifier.weight(1f))
            PremiumAction("چسباندن", Icons.Rounded.ContentPaste, onPasteImport, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PremiumAction("تست همه", Icons.Rounded.Bolt, onPingAll, Modifier.weight(1f))
            PremiumAction("اشتراک‌ها", Icons.Rounded.CloudSync, onOpenSubs, Modifier.weight(1f))
            PremiumAction("ابزارها", Icons.Rounded.Tune, onOpenTools, Modifier.weight(1f))
        }
        if (tunnelStatus.lastMessage.isNotBlank() &&
            (tunnelStatus.state == TunnelState.ERROR || tunnelStatus.state == TunnelState.TUN_READY_NO_CORE)) {
            Text(tunnelStatus.lastMessage, color = Color(0xFFFF7B85), fontSize = 12.sp)
        }
        Text("KIANA  •  DESIGNED FOR PRIVACY", color = PremiumMuted.copy(alpha = .65f),
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), fontSize = 9.sp, letterSpacing = 1.2.sp)
    }
}

@Composable
private fun PremiumMetric(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(19.dp), color = PremiumPanel,
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = .22f))) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 14.dp)) {
            Text(label, color = PremiumMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(value, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}

@Composable
private fun PremiumAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp), color = PremiumPanel,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .07f))) {
        Column(Modifier.padding(vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = PremiumBlue, modifier = Modifier.size(22.dp))
            Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun premiumSize(bytes: Long): String = when {
    bytes >= (1L shl 30) -> "%.1f GB".format(bytes / 1073741824.0)
    bytes >= (1L shl 20) -> "%.1f MB".format(bytes / 1048576.0)
    else -> "${bytes / 1024} KB"
}
