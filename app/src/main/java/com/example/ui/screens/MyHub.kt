package com.example.ui.screens

import android.content.*
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.SplitTunnelMode
import com.example.ui.KianaViewModel
import com.example.vpn.KianaVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GB = 1_073_741_824.0
private val messengers = setOf(
    "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
    "org.telegram.messenger.web", "org.thunderdog.challegram", "com.instagram.android"
)

private fun openTelegram(context: Context, message: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText("kiana", message))
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/chatvoyager")))
    }
}

/** Short connectivity check; deliberately contains no addresses, links or keys. */
private fun report(): String {
    fun reachable(url: String) = runCatching {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 5000
        c.readTimeout = 5000
        c.responseCode > 0
    }.getOrDefault(false)
    val status = KianaVpnService.runtimeStatus.value
    return "گزارش مشکل کیانا\nاندروید ${Build.VERSION.RELEASE} · ${Build.MODEL}\n" +
        "وضعیت: ${status.state}\n" +
        "اینترنت داخلی: ${if (reachable("https://www.aparat.com")) "وصل" else "قطع"}\n" +
        "اینترنت بین‌المللی (بدون VPN): ${if (reachable("https://www.cloudflare.com")) "وصل" else "قطع"}"
}

@Composable
fun MyHub() {
    val context = LocalContext.current
    val vm: KianaViewModel = viewModel()
    val subs by vm.subscriptions.collectAsState()
    val settings by vm.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("hub", Context.MODE_PRIVATE) }
    val referral = remember {
        prefs.getString("ref", null) ?: ("KYN-" + java.util.UUID.randomUUID().toString().take(6).uppercase())
            .also { prefs.edit().putString("ref", it).apply() }
    }
    var checking by remember { mutableStateOf(false) }
    var messengerOn by remember { mutableStateOf(prefs.getBoolean("messenger", false)) }
    val text = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary

    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val sub = subs.firstOrNull { it.totalBytes > 0 || it.expireEpochSeconds > 0 }
            if (sub != null) {
                val used = sub.uploadBytes + sub.downloadBytes
                val left = (sub.totalBytes - used).coerceAtLeast(0)
                val share = if (sub.totalBytes > 0) left.toFloat() / sub.totalBytes else 1f
                val days = if (sub.expireEpochSeconds > 0)
                    (sub.expireEpochSeconds - System.currentTimeMillis() / 1000) / 86400 else null

                // Forecast from usage observed by this app, once a full day of data exists.
                val now = System.currentTimeMillis()
                if (!prefs.contains("t_${sub.id}") || used < prefs.getLong("u_${sub.id}", 0)) {
                    prefs.edit().putLong("t_${sub.id}", now).putLong("u_${sub.id}", used).apply()
                }
                val span = (now - prefs.getLong("t_${sub.id}", now)) / 86_400_000.0
                val perDay = if (span >= 1) (used - prefs.getLong("u_${sub.id}", used)) / span else 0.0

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val track = MaterialTheme.colorScheme.surfaceVariant
                    val ring = if (share < 0.1f) Color(0xFFFF5C72) else accent
                    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                            val style = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(track, -90f, 360f, false, Offset.Zero, Size(size.width, size.height), style = style)
                            drawArc(ring, -90f, 360f * share, false, Offset.Zero, Size(size.width, size.height), style = style)
                        }
                        Text(if (sub.totalBytes > 0) "${(share * 100).toInt()}٪" else "∞",
                            fontWeight = FontWeight.Black, color = text)
                    }
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("اشتراک من", fontWeight = FontWeight.Black, fontSize = 18.sp, color = text)
                        if (sub.totalBytes > 0) Text("%.1f گیگ باقی‌مانده".format(left / GB), color = text)
                        if (days != null) Text("${days.coerceAtLeast(0)} روز تا انقضا", color = text)
                        if (perDay > 0 && sub.totalBytes > 0)
                            Text("با این مصرف حدود ${(left / perDay).toInt()} روز دیگر", color = accent, fontSize = 12.sp)
                    }
                }
                if (share < 0.15f || (days != null && days <= 3)) {
                    val gb = (sub.totalBytes / GB).toInt()
                    Button(
                        onClick = {
                            openTelegram(context, "سلام، می‌خواهم اشتراک $gb گیگ کیانا را تمدید کنم. کد من: $referral")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تمدید با یک لمس") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("حالت پیام‌رسان", fontWeight = FontWeight.Bold, color = text)
                    Text("فقط واتساپ، تلگرام و اینستاگرام", fontSize = 12.sp, color = text)
                }
                Switch(checked = messengerOn, onCheckedChange = { on ->
                    val installed = messengers.filter {
                        runCatching { context.packageManager.getPackageInfo(it, 0) }.isSuccess
                    }.toSet()
                    if (on && installed.isEmpty()) return@Switch
                    if (on) {
                        // Remember the previous choice so switching off restores it.
                        prefs.edit().putString("mode", settings.splitTunnelMode.name)
                            .putStringSet("apps", settings.splitTunnelPackages).apply()
                        vm.updateSettings {
                            it.copy(splitTunnelMode = SplitTunnelMode.ONLY, splitTunnelPackages = installed)
                        }
                    } else {
                        val mode = SplitTunnelMode.valueOf(prefs.getString("mode", null) ?: "OFF")
                        val apps = prefs.getStringSet("apps", emptySet()).orEmpty().toSet()
                        vm.updateSettings { it.copy(splitTunnelMode = mode, splitTunnelPackages = apps) }
                    }
                    messengerOn = on
                    prefs.edit().putBoolean("messenger", on).apply()
                })
            }
            OutlinedButton(
                enabled = !checking,
                onClick = {
                    checking = true
                    scope.launch {
                        val message = withContext(Dispatchers.IO) { report() }
                        checking = false
                        openTelegram(context, message)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (checking) "در حال بررسی…" else "مشکل دارم (گزارش کپی می‌شود)") }
            TextButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
                        Intent.EXTRA_TEXT,
                        "برای خرید VPN کیانا به @chatvoyager پیام بده و کد معرف $referral را بفرست."
                    )
                    context.startActivity(Intent.createChooser(send, "معرفی به دوستان"))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("معرفی به دوستان · کد شما $referral") }
        }
    }
}
