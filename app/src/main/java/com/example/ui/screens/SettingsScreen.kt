package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccentPalette
import com.example.data.model.AppSettings
import com.example.data.model.ThemeMode
import com.example.data.model.UiStyle
import com.example.ui.theme.KianaTheme
import com.example.ui.theme.paletteTones

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportAllCopy: () -> Unit,
    onExportAllShare: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kc = KianaTheme.colors
    var confirmClear by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Field?>(null) }
    fun set(change: (AppSettings) -> AppSettings) = onUpdateSettings(change)

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("تنظیمات", fontSize = 28.sp, fontWeight = FontWeight.Black)
        Text("تغییرات شبکه در اتصال بعدی اعمال می‌شوند", fontSize = 13.sp, color = kc.textSecondary)

        Group("موتور اتصال") {
            val context = androidx.compose.ui.platform.LocalContext.current
            var engine by remember { mutableStateOf(com.example.vpn.EnginePrefs.getEngine(context)) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.example.vpn.TunnelEngine.entries.forEach { option ->
                    FilterChip(
                        selected = engine == option,
                        onClick = { engine = option; com.example.vpn.EnginePrefs.setEngine(context, option) },
                        label = { Text(option.labelFa) }
                    )
                }
            }
            Text("Xray و sing-box دو هسته مستقل‌اند؛ پس از تغییر، اتصال را قطع و دوباره برقرار کنید.", fontSize = 12.sp, color = kc.textSecondary)
        }
        Group("ظاهر") {
            Text("طراحی صفحهٔ اصلی", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UiStyle.entries.forEach { style -> FilterChip(selected = settings.uiStyle == style, onClick = { set { it.copy(uiStyle = style) } }, label = { Text(style.labelFa) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(settings.themeMode == mode, { set { it.copy(themeMode = mode) } }, { Text(mode.labelFa) })
                }
            }
            val dark = MaterialTheme.colorScheme.background.red < 0.5f
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AccentPalette.entries.forEach { palette ->
                    Column(
                        Modifier.clickable { set { it.copy(accentPalette = palette) } }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(paletteTones(palette, dark).accent)
                                .border(if (settings.accentPalette == palette) 3.dp else 0.dp,
                                    if (settings.accentPalette == palette) kc.textPrimary else Color.Transparent, CircleShape)
                        )
                        Text(palette.labelFa, fontSize = 12.sp)
                    }
                }
            }
        }
        Group("مسیریابی") {
            Toggle("سایت‌های ایرانی", "اتصال مستقیم", settings.bypassIran) { v -> set { it.copy(bypassIran = v) } }
            Toggle("شبکهٔ محلی", "دسترسی مستقیم به LAN", settings.bypassLan) { v -> set { it.copy(bypassLan = v) } }
            Toggle("مسدودسازی تبلیغات", "بر اساس قوانین هسته", settings.blockAds) { v -> set { it.copy(blockAds = v) } }
            Toggle("IPv6", "عبور ترافیک IPv6", settings.enableIpv6) { v -> set { it.copy(enableIpv6 = v) } }
            Value("راهبرد دامنه", settings.domainStrategy) {
                val all = listOf("AsIs", "IPIfNonMatch", "IPOnDemand")
                set { it.copy(domainStrategy = all[(all.indexOf(it.domainStrategy) + 1) % all.size]) }
            }
        }
        Group("شبکه و DNS") {
            Value("Remote DNS", settings.remoteDns) {
                editing = Field("Remote DNS", settings.remoteDns, { it.isNotBlank() }) { v -> set { it.copy(remoteDns = v) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Cloudflare" to "https://1.1.1.1/dns-query", "Google" to "https://8.8.8.8/dns-query").forEach { (name, url) ->
                    FilterChip(settings.remoteDns == url, { set { it.copy(remoteDns = url) } }, { Text(name) })
                }
            }
            Value("MTU (۱۲۸۰ تا ۱۵۰۰)", "${settings.mtu}") {
                editing = Field("MTU", "${settings.mtu}", { it.toIntOrNull() in 1280..1500 }) { v -> set { it.copy(mtu = v.toInt()) } }
            }
            Value("پورت SOCKS", "${settings.socksPort}") {
                editing = Field("SOCKS", "${settings.socksPort}", { it.toIntOrNull() in 1024..65535 && it.toInt() != settings.httpPort }) { v -> set { it.copy(socksPort = v.toInt()) } }
            }
            Value("پورت HTTP", "${settings.httpPort}") {
                editing = Field("HTTP", "${settings.httpPort}", { it.toIntOrNull() in 1024..65535 && it.toInt() != settings.socksPort }) { v -> set { it.copy(httpPort = v.toInt()) } }
            }
        }
        Group("ضدفیلتر") {
            Toggle("Fragment", "تکه‌کردن TLS", settings.enableFragment) { v -> set { it.copy(enableFragment = v) } }
            if (settings.enableFragment) {
                Value("Packets", settings.fragmentPackets) {
                    editing = Field("Packets", settings.fragmentPackets, { it.isNotBlank() }) { v -> set { it.copy(fragmentPackets = v) } }
                }
                Value("Length", settings.fragmentLength) {
                    editing = Field("Length", settings.fragmentLength, { it.matches(Regex("\\d+-\\d+")) }) { v -> set { it.copy(fragmentLength = v) } }
                }
                Value("Interval", settings.fragmentInterval) {
                    editing = Field("Interval", settings.fragmentInterval, { it.matches(Regex("\\d+-\\d+")) }) { v -> set { it.copy(fragmentInterval = v) } }
                }
            }
            Toggle("Mux", "چند درخواست روی یک اتصال", settings.enableMux) { v -> set { it.copy(enableMux = v) } }
            if (settings.enableMux) {
                Value("هم‌زمانی Mux", "${settings.muxConcurrency}") {
                    editing = Field("Mux", "${settings.muxConcurrency}", { it.toIntOrNull() in 1..128 }) { v -> set { it.copy(muxConcurrency = v.toInt()) } }
                }
            }
        }
        Group("پینگ و گزارش") {
            Toggle("تست پس از افزودن", "پینگ کانفیگ‌های تازه", settings.autoPingOnImport) { v -> set { it.copy(autoPingOnImport = v) } }
            Toggle("پینگ خودکار", "هر ${settings.autoPingIntervalSec} ثانیه", settings.autoPingEnabled) { v -> set { it.copy(autoPingEnabled = v) } }
            Value("فاصلهٔ پینگ", "${settings.autoPingIntervalSec}s") {
                val all = listOf(15, 30, 60, 120)
                set { it.copy(autoPingIntervalSec = all[(all.indexOf(it.autoPingIntervalSec) + 1) % all.size]) }
            }
            Value("سطح گزارش", settings.logLevel) {
                val all = listOf("error", "warning", "info", "debug")
                set { it.copy(logLevel = all[(all.indexOf(it.logLevel) + 1) % all.size]) }
            }
        }
        Group("پشتیبان‌گیری") {
            Value("کپی همهٔ کانفیگ‌ها", "کپی", onExportAllCopy)
            Value("ارسال همهٔ کانفیگ‌ها", "اشتراک‌گذاری", onExportAllShare)
            TextButton({ confirmClear = true }) { Text("پاک کردن همه کانفیگ‌ها", color = kc.danger) }
        }
    }

    editing?.let { field ->
        var text by remember(field) { mutableStateOf(field.initial) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(field.title) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = {
                TextButton({ field.save(text.trim()); editing = null }, enabled = field.valid(text.trim())) { Text("ذخیره") }
            },
            dismissButton = { TextButton({ editing = null }) { Text("انصراف") } }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("پاک کردن تمام کانفیگ‌ها؟") },
            text = { Text("این عملیات قابل بازگشت نیست.") },
            confirmButton = { TextButton({ onClearAll(); confirmClear = false }) { Text("پاک کن", color = kc.danger) } },
            dismissButton = { TextButton({ confirmClear = false }) { Text("انصراف") } }
        )
    }
}

private class Field(val title: String, val initial: String, val valid: (String) -> Boolean, val save: (String) -> Unit)

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = KianaTheme.colors.cardBase, shadowElevation = 3.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Black, color = KianaTheme.colors.accent)
            content()
        }
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 12.sp, color = KianaTheme.colors.textSecondary)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun Value(title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
        Text(value, fontSize = 12.sp, color = KianaTheme.colors.textSecondary, maxLines = 1)
    }
}
