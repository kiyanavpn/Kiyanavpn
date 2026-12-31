package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FormatUtils
import com.example.data.model.AppSettings
import com.example.data.model.LogEntry
import com.example.data.model.LogLevel
import com.example.data.model.RoutingRuleEntity
import com.example.data.model.SplitTunnelMode
import com.example.ui.InstalledAppItem
import com.example.ui.components.EmptyHintCard
import com.example.ui.components.KianaGlassCard
import com.example.ui.components.LtrText
import com.example.ui.components.MicroTag
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KianaTheme
import com.example.vpn.CoreEngineKind
import com.example.vpn.TunnelCoreBridge

@Composable
fun ToolsScreen(
    initialTab: Int,
    routingRules: List<RoutingRuleEntity>,
    settings: AppSettings,
    installedApps: List<InstalledAppItem>,
    isLoadingApps: Boolean,
    logs: List<LogEntry>,
    onLoadApps: () -> Unit,
    onAddRule: (name: String, targetType: String, pattern: String, action: String) -> Unit,
    onToggleRule: (RoutingRuleEntity) -> Unit,
    onDeleteRule: (RoutingRuleEntity) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onCopyText: (String, String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kc = KianaTheme.colors
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) onLoadApps()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("ابزارها", fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Black, color = kc.textPrimary)
            Text("مسیریابی، تفکیک برنامه‌ها، گزارش‌ها و هسته", fontSize = 13.sp, color = kc.textSecondary)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("مسیریابی", "برنامه‌ها", "گزارش‌ها", "هسته").forEachIndexed { i, title ->
                val selected = selectedTab == i
                androidx.compose.material3.Surface(
                    onClick = { selectedTab = i },
                    modifier = Modifier.weight(1f),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = if (selected) kc.accent else kc.cardBase,
                    shadowElevation = 3.dp
                ) {
                    Text(
                        title,
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontSize = 12.sp,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else kc.textPrimary
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> RoutingTab(routingRules, settings, onAddRule, onToggleRule, onDeleteRule, onUpdateSettings)
            1 -> SplitTunnelTab(settings, installedApps, isLoadingApps, onUpdateSettings)
            2 -> LogsTab(logs, onCopyText, onClearLogs)
            3 -> CoreEngineTab(onCopyText)
        }
    }
}

@Composable
private fun RoutingTab(
    rules: List<RoutingRuleEntity>,
    settings: AppSettings,
    onAddRule: (String, String, String, String) -> Unit,
    onToggleRule: (RoutingRuleEntity) -> Unit,
    onDeleteRule: (RoutingRuleEntity) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    val kc = KianaTheme.colors
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            KianaGlassCard(contentPadding = 14.dp) {
                ToggleRow(
                    title = "دور زدن شبکه داخلی (LAN)",
                    checked = settings.bypassLan,
                    onToggle = { onUpdateSettings { s -> s.copy(bypassLan = it) } }
                )
                ToggleRow(
                    title = "دور زدن سایت‌ها و IPهای ایران (.ir)",
                    checked = settings.bypassIran,
                    onToggle = { onUpdateSettings { s -> s.copy(bypassIran = it) } }
                )
                ToggleRow(
                    title = "مسدودسازی تبلیغات (category-ads-all)",
                    checked = settings.blockAds,
                    onToggle = { onUpdateSettings { s -> s.copy(blockAds = it) } }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "قوانین سفارشی (${rules.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = kc.textPrimary
                )
                Button(
                    onClick = { showAdd = true },
                    colors = ButtonDefaults.buttonColors(containerColor = kc.accent),
                    modifier = Modifier.testTag("add_routing_rule_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("قانون جدید")
                }
            }
        }

        if (rules.isEmpty()) {
            item {
                EmptyHintCard(
                    title = "قانون سفارشی تعریف نشده",
                    subtitle = "دامنه یا CIDR دلخواه را برای هدایت مستقیم (direct)، پروکسی (proxy) یا مسدودسازی (block) اضافه کنید."
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                val actionColor = when (rule.action) {
                    "direct" -> kc.gold
                    "block" -> kc.danger
                    else -> kc.accent
                }
                KianaGlassCard(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.name, style = MaterialTheme.typography.titleSmall, color = kc.textPrimary)
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MicroTag(rule.targetType, kc.cyan)
                                MicroTag(rule.action, actionColor)
                                LtrText(rule.pattern, fontSize = 11.sp, color = kc.textSecondary)
                            }
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule) })
                        IconButton(onClick = { onDeleteRule(rule) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف قانون", tint = kc.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var pattern by remember { mutableStateOf("") }
        var targetType by remember { mutableStateOf("domain") }
        var action by remember { mutableStateOf("direct") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = kc.cardElevated,
            title = { Text("افزودن قانون مسیریابی", color = kc.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("الگو (مثلاً digikala.com یا 10.0.0.0/8)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("domain" to "دامنه", "ip" to "IP").forEach { (k, label) ->
                            FilterChip(selected = targetType == k, onClick = { targetType = k }, label = { Text(label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("direct" to "مستقیم", "proxy" to "پروکسی", "block" to "بلاک").forEach { (k, label) ->
                            FilterChip(selected = action == k, onClick = { action = k }, label = { Text(label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddRule(name, targetType, pattern, action)
                        showAdd = false
                    },
                    enabled = pattern.isNotBlank()
                ) { Text("افزودن") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SplitTunnelTab(
    settings: AppSettings,
    installedApps: List<InstalledAppItem>,
    isLoading: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    val kc = KianaTheme.colors
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query) {
        if (query.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SplitTunnelMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.splitTunnelMode == mode,
                    onClick = { onUpdateSettings { s -> s.copy(splitTunnelMode = mode) } },
                    label = { Text(mode.labelFa, fontSize = 11.sp) }
                )
            }
        }
        Text(
            text = when (settings.splitTunnelMode) {
                SplitTunnelMode.OFF -> "همه برنامه‌ها از VPN استفاده می‌کنند."
                SplitTunnelMode.ONLY -> "فقط برنامه‌های تیک‌خورده از VPN استفاده می‌کنند."
                SplitTunnelMode.BYPASS -> "برنامه‌های تیک‌خورده از VPN استفاده نمی‌کنند."
            },
            style = MaterialTheme.typography.bodySmall,
            color = kc.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("جستجوی برنامه نصب‌شده...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = kc.accent)
            }
        } else {
            Text(
                text = "${settings.splitTunnelPackages.size} برنامه انتخاب شده",
                style = MaterialTheme.typography.labelSmall,
                color = kc.gold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = app.packageName in settings.splitTunnelPackages
                    KianaGlassCard(
                        borderColor = if (checked) kc.accent.copy(alpha = 0.5f) else kc.rim,
                        cornerRadius = 14.dp,
                        contentPadding = 10.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    onUpdateSettings { s ->
                                        val next = if (isChecked) s.splitTunnelPackages + app.packageName
                                        else s.splitTunnelPackages - app.packageName
                                        // Ticking an app means "only these use the VPN".
                                        val mode = if (isChecked && s.splitTunnelMode == SplitTunnelMode.OFF) {
                                            SplitTunnelMode.ONLY
                                        } else s.splitTunnelMode
                                        s.copy(splitTunnelPackages = next, splitTunnelMode = mode)
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyMedium, color = kc.textPrimary)
                                LtrText(app.packageName, fontSize = 10.sp, color = kc.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogsTab(
    logs: List<LogEntry>,
    onCopyText: (String, String) -> Unit,
    onClearLogs: () -> Unit
) {
    val kc = KianaTheme.colors
    var levelFilter by remember { mutableStateOf<LogLevel?>(null) }
    val shown = remember(logs, levelFilter) {
        if (levelFilter == null) logs else logs.filter { it.level == levelFilter }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = levelFilter == null, onClick = { levelFilter = null }, label = { Text("همه") })
                LogLevel.entries.forEach { lv ->
                    FilterChip(selected = levelFilter == lv, onClick = { levelFilter = lv }, label = { LtrText(lv.name, fontSize = 10.sp) })
                }
            }
            Row {
                IconButton(onClick = {
                    val dump = shown.joinToString("\n") {
                        "[${FormatUtils.formatTimeShort(it.timestampMs)}] [${it.level}] [${it.tag}] ${it.message}"
                    }
                    onCopyText(dump, "گزارش‌ها")
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی گزارش‌ها", tint = kc.cyan, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onClearLogs) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "پاک کردن گزارش‌ها", tint = kc.danger, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.id }) { entry ->
                val color = when (entry.level) {
                    LogLevel.INFO -> kc.accent
                    LogLevel.WARN -> kc.gold
                    LogLevel.ERROR -> kc.danger
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(kc.cardBase)
                        .border(1.dp, kc.rim, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LtrText(FormatUtils.formatTimeShort(entry.timestampMs), fontSize = 10.sp, color = kc.textMuted)
                            MicroTag(entry.tag, color)
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(entry.message, style = MaterialTheme.typography.bodySmall, color = kc.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoreEngineTab(onCopyText: (String, String) -> Unit) {
    val kc = KianaTheme.colors
    val xrayCoreReady = remember { TunnelCoreBridge.isXrayAvailable() }
    val singBoxCoreReady = remember { TunnelCoreBridge.isSingBoxAvailable() }
    val allCoresReady = xrayCoreReady && singBoxCoreReady
    val workflow = TunnelCoreBridge.githubActionsWorkflowSnippet

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        KianaGlassCard(
            borderColor = if (allCoresReady) kc.accent.copy(alpha = 0.5f) else kc.gold.copy(alpha = 0.5f)
        ) {
            Text(
                text = "وضعیت موتورهای اتصال",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (allCoresReady) kc.accent else kc.gold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("Xray: " + (if (xrayCoreReady) "آماده" else "موجود نیست") + " · sing-box: " + (if (singBoxCoreReady) "آماده" else "موجود نیست"), style = MaterialTheme.typography.bodySmall, color = kc.textSecondary)
            Text("موتور انتخاب‌شده از بخش تنظیمات اتصال استفاده می‌شود.", style = MaterialTheme.typography.bodySmall, color = kc.textSecondary)
        }

        KianaGlassCard {
            Text(
                text = "ساخت APK با دو هسته Xray و sing-box",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = kc.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "در بیلد نهایی، کتابخانه‌های بومی Xray، sing-box و HEV به‌صورت نسخه‌بندی‌شده دریافت و در APK بسته‌بندی می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = kc.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(kc.cardBase)
                    .border(1.dp, kc.rim, RoundedCornerShape(12.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = workflow,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        color = kc.cyan
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onCopyText(workflow, "GitHub Actions YAML") },
                colors = ButtonDefaults.buttonColors(containerColor = kc.accent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("کپی فایل GitHub Actions")
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = KianaTheme.colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
