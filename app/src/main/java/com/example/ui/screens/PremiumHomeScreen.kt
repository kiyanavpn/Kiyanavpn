package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FormatUtils
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.SubscriptionEntity
import com.example.ui.DiagnosticsState
import com.example.ui.components.KianaGlassCard
import com.example.ui.components.LiveTrafficSparkline
import com.example.ui.theme.KianaTheme
import com.example.vpn.TunnelRuntimeStatus
import com.example.vpn.TunnelState
import kotlinx.coroutines.delay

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
    subscriptions: List<SubscriptionEntity> = emptyList(),
    syncingSubscriptionIds: Set<String> = emptySet(),
    onSyncSubscriptions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = KianaTheme.colors
    val connected = tunnelStatus.state == TunnelState.CONNECTED_NATIVE
    val connecting = tunnelStatus.state == TunnelState.CONNECTING ||
        tunnelStatus.state == TunnelState.TUN_READY_NO_CORE
    val statusColor = when {
        connected -> colors.accent
        connecting -> colors.gold
        tunnelStatus.state == TunnelState.ERROR -> colors.danger
        else -> colors.textMuted
    }
    val statusLabel = when (tunnelStatus.state) {
        TunnelState.CONNECTED_NATIVE -> "اتصال امن برقرار است"
        TunnelState.CONNECTING -> "در حال اتصال"
        TunnelState.TUN_READY_NO_CORE -> "در حال آماده‌سازی تونل"
        TunnelState.ERROR -> "اتصال برقرار نشد"
        TunnelState.DISCONNECTED -> "آمادهٔ اتصال"
    }

    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(connected, tunnelStatus.connectedSinceMs) {
        val connectedAt = tunnelStatus.connectedSinceMs
        elapsed = 0L
        while (connected && connectedAt != null) {
            elapsed = (System.currentTimeMillis() - connectedAt).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            top = 8.dp,
            end = 16.dp,
            bottom = 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "کنترل اتصال",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "$profileCount سرور آمادهٔ استفاده",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                TextButton(onClick = onToggleDesign) {
                    Text("کلاسیک", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            KianaGlassCard(
                borderColor = statusColor.copy(alpha = 0.48f),
                cornerRadius = 28.dp,
                contentPadding = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                statusLabel,
                                modifier = Modifier.padding(start = 8.dp),
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                        Text(
                            activeProfile?.remark ?: "یک سرور برای شروع انتخاب کنید",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onOpenServers)
                        )
                        Text(
                            if (connected) FormatUtils.formatDuration(elapsed)
                            else activeProfile?.let { "${it.protocolEnum.label} · ${it.address}" }
                                ?: "اتصال خصوصی، با کنترل شما",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onToggleConnect,
                        enabled = !connecting,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("home_connect_button"),
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            statusColor.copy(alpha = 0.55f)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (connected) Icons.Rounded.Shield else Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (connected) "قطع اتصال" else "اتصال",
                                tint = statusColor,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
                if (tunnelStatus.lastMessage.isNotBlank() &&
                    (tunnelStatus.state == TunnelState.ERROR ||
                        tunnelStatus.state == TunnelState.TUN_READY_NO_CORE)
                ) {
                    Text(
                        tunnelStatus.lastMessage,
                        modifier = Modifier.padding(top = 12.dp),
                        color = if (tunnelStatus.state == TunnelState.ERROR) colors.danger else colors.gold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TrafficMetric(
                    label = "دریافت",
                    value = FormatUtils.formatSpeed(diagnostics.currentRxSpeed),
                    modifier = Modifier.weight(1f)
                )
                TrafficMetric(
                    label = "ارسال",
                    value = FormatUtils.formatSpeed(diagnostics.currentTxSpeed),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            KianaGlassCard(cornerRadius = 22.dp, contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Speed, null, tint = colors.accent)
                    Text(
                        "ترافیک زنده",
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${diagnostics.pingProgressDone}/${diagnostics.pingProgressTotal}".takeIf {
                            diagnostics.isBatchPinging
                        } ?: "${activeProfile?.latencyMs?.takeIf { it > 0 }?.let { "$it ms" } ?: "—"} پینگ",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clickable(
                            enabled = !diagnostics.isBatchPinging,
                            onClick = onPingActive
                        )
                    )
                }
                LiveTrafficSparkline(
                    samples = diagnostics.speedHistory,
                    modifier = Modifier.padding(top = 8.dp)
                )
                NetworkQuality(
                    latencyMs = activeProfile?.latencyMs,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        item {
            KianaGlassCard(
                cornerRadius = 22.dp,
                contentPadding = 16.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = colors.accent)
                    Text(
                        "وضعیت شبکه",
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        fontWeight = FontWeight.Bold
                    )
                    AssistChip(
                        onClick = onCheckIp,
                        label = {
                            Text(if (diagnostics.isCheckingIp) "در حال بررسی" else "بررسی")
                        },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                        enabled = !diagnostics.isCheckingIp
                    )
                }
                Text(
                    diagnostics.ipInfo?.ip ?: diagnostics.ipError ?: "برای بررسی IP عمومی لمس کنید",
                    modifier = Modifier.padding(top = 8.dp),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                val location = diagnostics.ipInfo?.let {
                    listOf(it.city, it.country, it.isp).filter(String::isNotBlank).joinToString(" · ")
                }
                if (!location.isNullOrBlank()) {
                    Text(
                        location,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    if (connected) "ترافیک از مسیر VPN عبور می‌کند"
                    else "آزمایش مسیر پس از اتصال در دسترس است",
                    modifier = Modifier.padding(top = 5.dp),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (subscriptions.isNotEmpty()) {
            item {
                val subscription = subscriptions.first()
                val usedBytes = (subscription.uploadBytes + subscription.downloadBytes)
                    .coerceAtLeast(0L)
                KianaGlassCard(
                    cornerRadius = 22.dp,
                    contentPadding = 16.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudSync, null, tint = colors.accent)
                        Text(
                            "اشتراک",
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = onSyncSubscriptions,
                            enabled = syncingSubscriptionIds.isEmpty()
                        ) {
                            Text(
                                if (syncingSubscriptionIds.isEmpty()) "به‌روزرسانی"
                                else "در حال دریافت…"
                            )
                        }
                    }
                    Text(
                        subscription.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val remaining = if (subscription.totalBytes > 0L) {
                        "باقی‌مانده ${FormatUtils.formatBytes(
                            (subscription.totalBytes - usedBytes).coerceAtLeast(0L)
                        )} از ${FormatUtils.formatBytes(subscription.totalBytes)}"
                    } else {
                        "${subscription.nodeCount} سرور · مصرف ${FormatUtils.formatBytes(usedBytes)}"
                    }
                    Text(
                        remaining,
                        modifier = Modifier.padding(top = 4.dp),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (subscription.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = {
                                (usedBytes.toFloat() / subscription.totalBytes).coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .height(6.dp)
                                .clip(CircleShape),
                            color = colors.accent,
                            trackColor = colors.rim
                        )
                    }
                    subscription.lastError?.let {
                        Text(
                            it,
                            modifier = Modifier.padding(top = 8.dp),
                            color = colors.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = onOpenSubs) {
                        Text("مدیریت اشتراک‌ها")
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("دسترسی سریع", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction("سرورها", Icons.Rounded.Router, Modifier.weight(1f), onOpenServers)
                    QuickAction("تست همه", Icons.Rounded.Bolt, Modifier.weight(1f), onPingAll,
                        enabled = !diagnostics.isBatchPinging)
                    QuickAction("ابزارها", Icons.Rounded.Tune, Modifier.weight(1f), onOpenTools)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction("اسکن QR", Icons.Rounded.QrCodeScanner, Modifier.weight(1f), onOpenQrScanner)
                    QuickAction("چسباندن", Icons.Rounded.ContentPaste, Modifier.weight(1f), onPasteImport)
                    QuickAction("افزودن", Icons.Rounded.Add, Modifier.weight(1f), onOpenImport)
                }
            }
        }
    }
}

@Composable
private fun TrafficMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = KianaTheme.colors
    KianaGlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        contentPadding = 14.dp
    ) {
        Text(label, color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
        Text(
            value,
            modifier = Modifier.padding(top = 5.dp),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NetworkQuality(latencyMs: Int?, modifier: Modifier = Modifier) {
    val colors = KianaTheme.colors
    val (label, fraction, tint) = when {
        latencyMs == null || latencyMs <= 0 -> Triple("هنوز اندازه‌گیری نشده", 0f, colors.textMuted)
        latencyMs < 120 -> Triple("عالی · $latencyMs ms", 1f, colors.accent)
        latencyMs < 250 -> Triple("خوب · $latencyMs ms", 0.72f, colors.accent)
        latencyMs < 500 -> Triple("متوسط · $latencyMs ms", 0.42f, colors.gold)
        else -> Triple("ضعیف · $latencyMs ms", 0.18f, colors.danger)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Dns, null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                "کیفیت مسیر",
                modifier = Modifier.weight(1f).padding(start = 7.dp),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelMedium
            )
            Text(label, color = tint, style = MaterialTheme.typography.labelMedium)
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
            color = tint,
            trackColor = colors.rim
        )
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val colors = KianaTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.cardBase,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.rim)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 13.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(21.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
