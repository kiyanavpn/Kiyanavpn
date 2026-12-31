package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyProfileEntity
import com.example.ui.DiagnosticsState
import com.example.ui.components.Gold
import com.example.ui.components.GoldBrush
import com.example.vpn.TunnelRuntimeStatus
import com.example.vpn.TunnelState
import kotlin.math.cos
import kotlin.math.sin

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
    val ivory = Color(0xFFF5EBD4)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onToggleDesign, Modifier.align(Alignment.End)) { Text("طرح کلاسیک ›", color = Gold, fontSize = 12.sp) }
        Box(
            Modifier.size(250.dp).clip(CutCornerShape(125.dp)).clickable(onClick = onToggleConnect).testTag("home_connect_button"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                for (i in 0 until 72) {
                    val a = i * (2 * Math.PI / 72)
                    val inner = if (i % 6 == 0) r - 18.dp.toPx() else r - 10.dp.toPx()
                    drawLine(
                        Gold.copy(alpha = if (connected) 1f else .35f),
                        center + androidx.compose.ui.geometry.Offset(cos(a).toFloat() * inner, sin(a).toFloat() * inner),
                        center + androidx.compose.ui.geometry.Offset(cos(a).toFloat() * r, sin(a).toFloat() * r),
                        2.dp.toPx()
                    )
                }
                drawCircle(GoldBrush, r - 30.dp.toPx(), style = Stroke(3.dp.toPx()))
                drawCircle(Gold.copy(alpha = .25f), r - 40.dp.toPx(), style = Stroke(1.dp.toPx()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⏻", color = Gold, fontSize = 56.sp)
                Text(
                    when (tunnelStatus.state) {
                        TunnelState.CONNECTED_NATIVE -> "متصل"
                        TunnelState.CONNECTING -> "در حال اتصال"
                        TunnelState.ERROR -> "ناموفق"
                        else -> "لمس کنید"
                    },
                    color = ivory, fontWeight = FontWeight.Black, fontSize = 18.sp
                )
            }
        }
        if (tunnelStatus.state == TunnelState.ERROR) Text(tunnelStatus.lastMessage, color = Color(0xFFE57373), fontSize = 12.sp)
        Plaque(Modifier.fillMaxWidth(), onOpenServers) {
            Text("سرور اختصاصی", color = Gold, fontSize = 12.sp)
            Text(activeProfile?.remark ?: "انتخاب کنید", color = ivory, fontSize = 22.sp, fontFamily = FontFamily.Serif)
            Text("$profileCount کانفیگ", color = ivory, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple("دریافت", "${diagnostics.currentRxSpeed / 1024} KB/s", onCheckIp),
                Triple("پینگ", activeProfile?.latencyMs?.let { "$it ms" } ?: "تست", onPingActive),
                Triple("ارسال", "${diagnostics.currentTxSpeed / 1024} KB/s", onCheckIp)
            ).forEach { (label, value, click) ->
                Plaque(Modifier.weight(1f), click) {
                    Text(label, color = Gold, fontSize = 11.sp)
                    Text(value, color = ivory, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Plaque(Modifier.fillMaxWidth(), onCheckIp) {
            Text(diagnostics.ipInfo?.let { "${it.ip} ${it.countryCode}" } ?: "نمایش IP من", color = ivory)
        }
        listOf(
            "اسکن QR" to onOpenQrScanner, "چسباندن کانفیگ" to onPasteImport, "افزودن دستی" to onOpenImport,
            "تست همهٔ سرورها" to onPingAll, "اشتراک‌ها" to onOpenSubs, "ابزارها" to onOpenTools
        ).forEach { (label, click) ->
            Column(Modifier.fillMaxWidth().clickable(onClick = click).padding(vertical = 6.dp)) {
                Text("◇  $label", color = ivory, fontSize = 15.sp)
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(Gold.copy(alpha = .25f)))
            }
        }
    }
}

@Composable
private fun Plaque(modifier: Modifier, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(CutCornerShape(16.dp)).background(Color(0xFF13110D))
            .border(1.dp, GoldBrush, CutCornerShape(16.dp)).clickable(onClick = onClick).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
