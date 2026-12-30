package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.XuiConfigParser
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import com.example.data.model.SecurityType
import com.example.data.model.TransportType
import com.example.ui.theme.KianaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigEditorSheet(
    editingProfile: ProxyProfileEntity?,
    onDismiss: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onImportSmart: (raw: String, optionalSubTitle: String) -> Unit,
    onSaveManual: (ProxyProfileEntity) -> Unit
) {
    val kc = KianaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(editingProfile) { mutableIntStateOf(if (editingProfile != null) 1 else 0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = kc.cardElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (editingProfile != null) "ویرایش کانفیگ X-UI" else "افزودن کانفیگ X-UI",
                style = MaterialTheme.typography.headlineSmall,
                color = kc.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (editingProfile == null) {
                SecondaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("وارد کردن هوشمند") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("ساخت دستی کامل") }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (selectedTab == 0 && editingProfile == null) {
                SmartImportTab(
                    onOpenQrScanner = {
                        onDismiss()
                        onOpenQrScanner()
                    },
                    onImport = { raw, subTitle ->
                        onImportSmart(raw, subTitle)
                        onDismiss()
                    }
                )
            } else {
                ManualBuilderTab(
                    initial = editingProfile,
                    onSave = {
                        onSaveManual(it)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun SmartImportTab(
    onOpenQrScanner: () -> Unit,
    onImport: (raw: String, optionalSubTitle: String) -> Unit
) {
    val kc = KianaTheme.colors
    val clipboard = LocalClipboardManager.current
    var rawText by remember { mutableStateOf("") }
    var subTitle by remember { mutableStateOf("") }

    val singleLine = remember(rawText) {
        rawText.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }.singleOrNull()
    }
    val isSubscriptionUrl = remember(singleLine) {
        singleLine != null && XuiConfigParser.looksLikeSubscriptionUrl(singleLine)
    }
    val preview = remember(rawText, isSubscriptionUrl) {
        if (rawText.isBlank() || isSubscriptionUrl) null else XuiConfigParser.parseBatch(rawText)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenQrScanner,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sheet_scan_qr")
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp), tint = kc.gold)
                Spacer(modifier = Modifier.width(6.dp))
                Text("اسکن QR", color = kc.gold)
            }
            OutlinedButton(
                onClick = {
                    clipboard.getText()?.text?.let { rawText = it }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sheet_paste_clipboard")
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("کلیپ‌بورد")
            }
        }

        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            label = { Text("لینک کانفیگ، لینک سابسکریپشن، Base64 یا JSON") },
            placeholder = {
                LtrText("vless:// · vmess:// · trojan:// · hy2:// · https://.../sub", fontSize = 11.sp)
            },
            minLines = 5,
            maxLines = 9,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_import_input")
        )

        if (isSubscriptionUrl) {
            KianaGlassCard(
                borderColor = kc.gold.copy(alpha = 0.55f),
                contentPadding = 12.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = kc.gold, modifier = Modifier.size(20.dp))
                    Text(
                        text = "لینک سابسکریپشن X-UI شناسایی شد",
                        style = MaterialTheme.typography.labelLarge,
                        color = kc.gold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "سرورها، حجم باقی‌مانده و تاریخ انقضا به‌صورت خودکار دریافت و پینگ گرفته می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = kc.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subTitle,
                    onValueChange = { subTitle = it },
                    label = { Text("عنوان اشتراک (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (preview != null) {
            KianaGlassCard(
                borderColor = if (preview.profiles.isNotEmpty()) kc.accent.copy(alpha = 0.5f) else kc.danger.copy(alpha = 0.5f),
                contentPadding = 12.dp
            ) {
                if (preview.profiles.isNotEmpty()) {
                    Text(
                        text = "${preview.profiles.size} کانفیگ شناسایی شد",
                        style = MaterialTheme.typography.labelLarge,
                        color = kc.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    preview.profiles.take(3).forEach { p ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            MicroTag(p.protocolEnum.label, protocolColor(p.protocolEnum))
                            MicroTag(p.transportEnum.displayLabel, kc.cyan)
                            if (p.security != "none") {
                                MicroTag(p.securityEnum.displayLabel, kc.gold)
                            }
                            LtrText(p.endpointLabel, fontSize = 11.sp, color = kc.textSecondary)
                        }
                    }
                    if (preview.profiles.size > 3) {
                        Text(
                            text = "و ${preview.profiles.size - 3} کانفیگ دیگر...",
                            style = MaterialTheme.typography.labelSmall,
                            color = kc.textMuted
                        )
                    }
                } else {
                    Text(
                        text = preview.errors.firstOrNull() ?: "فرمت ورودی معتبر نیست",
                        style = MaterialTheme.typography.bodySmall,
                        color = kc.danger
                    )
                }
            }
        }

        val canSubmit = isSubscriptionUrl || (preview != null && preview.profiles.isNotEmpty())
        Button(
            onClick = { onImport(rawText, subTitle) },
            enabled = canSubmit,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isSubscriptionUrl) kc.gold else kc.accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("smart_import_submit")
        ) {
            Text(
                text = when {
                    isSubscriptionUrl -> "دریافت اشتراک و تست پینگ"
                    preview != null && preview.profiles.isNotEmpty() -> "وارد کردن ${preview.profiles.size} کانفیگ"
                    else -> "وارد کردن"
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ManualBuilderTab(
    initial: ProxyProfileEntity?,
    onSave: (ProxyProfileEntity) -> Unit
) {
    val kc = KianaTheme.colors
    var protocol by remember { mutableStateOf(initial?.protocolEnum ?: ProxyProtocol.VLESS) }
    var remark by remember { mutableStateOf(initial?.remark.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var portStr by remember { mutableStateOf((initial?.port ?: 443).toString()) }
    var userId by remember { mutableStateOf(initial?.userIdOrPassword.orEmpty()) }
    var method by remember { mutableStateOf(initial?.method.orEmpty().ifBlank { "aes-256-gcm" }) }
    var flow by remember { mutableStateOf(initial?.flow.orEmpty()) }
    var transport by remember { mutableStateOf(initial?.transportEnum ?: TransportType.TCP) }
    var security by remember { mutableStateOf(initial?.securityEnum ?: SecurityType.REALITY) }
    var sni by remember { mutableStateOf(initial?.sni.orEmpty()) }
    var fingerprint by remember { mutableStateOf(initial?.fingerprint.orEmpty().ifBlank { "chrome" }) }
    var alpn by remember { mutableStateOf(initial?.alpn.orEmpty()) }
    var publicKey by remember { mutableStateOf(initial?.publicKey.orEmpty()) }
    var shortId by remember { mutableStateOf(initial?.shortId.orEmpty()) }
    var spiderX by remember { mutableStateOf(initial?.spiderX.orEmpty().ifBlank { "/" }) }
    var host by remember { mutableStateOf(initial?.host.orEmpty()) }
    var path by remember { mutableStateOf(initial?.path.orEmpty()) }
    var serviceName by remember { mutableStateOf(initial?.serviceName.orEmpty()) }
    var allowInsecure by remember { mutableStateOf(initial?.allowInsecure ?: false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("پروتکل", style = MaterialTheme.typography.labelLarge, color = kc.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ProxyProtocol.VLESS, ProxyProtocol.VMESS, ProxyProtocol.TROJAN).forEach { p ->
                FilterChip(
                    selected = protocol == p,
                    onClick = { protocol = p },
                    label = { LtrText(p.label, fontSize = 11.sp) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ProxyProtocol.SHADOWSOCKS, ProxyProtocol.WIREGUARD, ProxyProtocol.HYSTERIA2).forEach { p ->
                FilterChip(
                    selected = protocol == p,
                    onClick = { protocol = p },
                    label = { LtrText(p.label, fontSize = 11.sp) }
                )
            }
        }

        OutlinedTextField(
            value = remark,
            onValueChange = { remark = it },
            label = { Text("نام نمایشی (Remark)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("آدرس سرور / IP") },
                singleLine = true,
                modifier = Modifier.weight(2f)
            )
            OutlinedTextField(
                value = portStr,
                onValueChange = { portStr = it.filter(Char::isDigit).take(5) },
                label = { Text("پورت") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = userId,
            onValueChange = { userId = it },
            label = {
                Text(
                    when (protocol) {
                        ProxyProtocol.VLESS, ProxyProtocol.VMESS -> "UUID"
                        ProxyProtocol.WIREGUARD -> "Private Key"
                        else -> "رمز عبور (Password)"
                    }
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (protocol == ProxyProtocol.SHADOWSOCKS) {
            OutlinedTextField(
                value = method,
                onValueChange = { method = it },
                label = { Text("Method (مثلاً aes-256-gcm یا 2022-blake3-...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (protocol in setOf(ProxyProtocol.VLESS, ProxyProtocol.VMESS, ProxyProtocol.TROJAN)) {
            Text("انتقال (Transport)", style = MaterialTheme.typography.labelLarge, color = kc.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TransportType.TCP, TransportType.WS, TransportType.GRPC).forEach { t ->
                    FilterChip(
                        selected = transport == t,
                        onClick = { transport = t },
                        label = { LtrText(t.displayLabel, fontSize = 11.sp) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TransportType.XHTTP, TransportType.HTTP_UPGRADE, TransportType.KCP).forEach { t ->
                    FilterChip(
                        selected = transport == t,
                        onClick = { transport = t },
                        label = { LtrText(t.displayLabel, fontSize = 11.sp) }
                    )
                }
            }

            if (transport in setOf(TransportType.WS, TransportType.XHTTP, TransportType.HTTP_UPGRADE)) {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("Path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Host Header") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (transport == TransportType.GRPC) {
                OutlinedTextField(
                    value = serviceName,
                    onValueChange = { serviceName = it },
                    label = { Text("gRPC ServiceName") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text("امنیت (Security)", style = MaterialTheme.typography.labelLarge, color = kc.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SecurityType.entries.forEach { s ->
                    FilterChip(
                        selected = security == s,
                        onClick = { security = s },
                        label = { LtrText(s.displayLabel, fontSize = 11.sp) }
                    )
                }
            }

            if (security != SecurityType.NONE) {
                OutlinedTextField(
                    value = sni,
                    onValueChange = { sni = it },
                    label = { Text("SNI / ServerName") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fingerprint,
                        onValueChange = { fingerprint = it },
                        label = { Text("Fingerprint") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = alpn,
                        onValueChange = { alpn = it },
                        label = { Text("ALPN") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (security == SecurityType.REALITY) {
                OutlinedTextField(
                    value = publicKey,
                    onValueChange = { publicKey = it },
                    label = { Text("Reality PublicKey (pbk)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = shortId,
                        onValueChange = { shortId = it },
                        label = { Text("ShortId (sid)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = flow,
                        onValueChange = { flow = it },
                        label = { Text("Flow (vision)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = spiderX,
                    onValueChange = { spiderX = it },
                    label = { Text("SpiderX (spx)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (protocol == ProxyProtocol.WIREGUARD) {
            OutlinedTextField(
                value = publicKey,
                onValueChange = { publicKey = it },
                label = { Text("Peer PublicKey") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
            Text("اجازه گواهی نامعتبر (allowInsecure)", color = kc.textSecondary)
        }

        Button(
            onClick = {
                val port = portStr.toIntOrNull()?.coerceIn(1, 65535) ?: 443
                val entity = (initial ?: ProxyProfileEntity(
                    remark = "",
                    protocol = protocol.scheme,
                    address = "",
                    port = port
                )).copy(
                    remark = remark.trim().ifBlank { "${protocol.label} · $address:$port" },
                    protocol = protocol.scheme,
                    address = address.trim(),
                    port = port,
                    userIdOrPassword = userId.trim(),
                    method = method.trim(),
                    flow = flow.trim(),
                    network = transport.value,
                    security = security.value,
                    sni = sni.trim(),
                    fingerprint = fingerprint.trim(),
                    alpn = alpn.trim(),
                    publicKey = publicKey.trim(),
                    shortId = shortId.trim(),
                    spiderX = spiderX.trim(),
                    host = host.trim(),
                    path = path.trim(),
                    serviceName = serviceName.trim(),
                    allowInsecure = allowInsecure,
                    rawUri = "",
                    rawJsonOutbound = ""
                )
                onSave(entity)
            },
            enabled = address.isNotBlank() && userId.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = kc.accent),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("manual_save_button")
        ) {
            Text("ذخیره کانفیگ", fontWeight = FontWeight.Bold)
        }
    }
}
