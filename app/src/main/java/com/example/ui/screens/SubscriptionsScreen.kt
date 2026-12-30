package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FormatUtils
import com.example.data.model.SubscriptionEntity
import com.example.ui.theme.KianaTheme

@Composable
fun SubscriptionsScreen(
    subscriptions: List<SubscriptionEntity>,
    syncingIds: Set<String>,
    onAddSubscription: (title: String, url: String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onSyncOne: (SubscriptionEntity) -> Unit,
    onSyncAll: () -> Unit,
    onToggleEnabled: (SubscriptionEntity) -> Unit,
    onCopyUrl: (SubscriptionEntity) -> Unit,
    onDelete: (SubscriptionEntity, removeNodes: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val kc = KianaTheme.colors
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SubscriptionEntity?>(null) }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("اشتراک‌ها", fontSize = 28.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp))
        Text("${subscriptions.size} اشتراک", fontSize = 13.sp, color = kc.textSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ adding = true }, { Text("+ افزودن") })
            AssistChip(onOpenQrScanner, { Text("اسکن QR") })
            AssistChip(onSyncAll, { Text("به‌روزرسانی همه") }, enabled = subscriptions.isNotEmpty() && syncingIds.isEmpty())
        }
        if (subscriptions.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لینک اشتراک X-UI خود را اضافه کنید", color = kc.textSecondary)
            }
        }
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(subscriptions, key = { it.id }) { sub ->
                val used = sub.uploadBytes + sub.downloadBytes
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = kc.cardBase, shadowElevation = 3.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(sub.title, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${sub.nodeCount} سرور · ${FormatUtils.formatRelativeTime(sub.lastUpdatedAt)}", fontSize = 12.sp, color = kc.textSecondary)
                            }
                            Switch(sub.enabled, { onToggleEnabled(sub) })
                        }
                        if (sub.totalBytes > 0) {
                            Text(
                                "باقی‌مانده: ${FormatUtils.formatBytes((sub.totalBytes - used).coerceAtLeast(0))} از ${FormatUtils.formatBytes(sub.totalBytes)}",
                                fontWeight = FontWeight.Bold
                            )
                            LinearProgressIndicator(
                                progress = { (used.toFloat() / sub.totalBytes).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = kc.accent
                            )
                        } else {
                            Text("مصرف: ${FormatUtils.formatBytes(used)}")
                        }
                        if (sub.expireEpochSeconds > 0) {
                            Text("اعتبار: ${FormatUtils.formatExpiryRemaining(sub.expireEpochSeconds)}", fontSize = 13.sp)
                        }
                        sub.lastError?.let { Text(it, color = kc.danger, fontSize = 12.sp) }
                        Row {
                            TextButton({ onSyncOne(sub) }, enabled = sub.id !in syncingIds) {
                                Text(if (sub.id in syncingIds) "در حال دریافت…" else "به‌روزرسانی")
                            }
                            TextButton({ onCopyUrl(sub) }) { Text("کپی لینک") }
                            TextButton({ deleting = sub }) { Text("حذف", color = kc.danger) }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        val valid = url.trim().startsWith("http://") || url.trim().startsWith("https://")
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("اشتراک تازه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("نام") }, singleLine = true)
                    OutlinedTextField(url, { url = it }, label = { Text("لینک اشتراک") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton({ onAddSubscription(title.trim().ifBlank { "اشتراک من" }, url.trim()); adding = false }, enabled = valid) { Text("افزودن") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("انصراف") } }
        )
    }
    deleting?.let { sub ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف «${sub.title}»") },
            text = { Text("سرورهای این اشتراک هم حذف شوند؟") },
            confirmButton = { TextButton({ onDelete(sub, true); deleting = null }) { Text("حذف با سرورها", color = kc.danger) } },
            dismissButton = {
                Row {
                    TextButton({ onDelete(sub, false); deleting = null }) { Text("فقط اشتراک") }
                    TextButton({ deleting = null }) { Text("انصراف") }
                }
            }
        )
    }
}
