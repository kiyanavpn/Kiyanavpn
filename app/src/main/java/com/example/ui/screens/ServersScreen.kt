package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import com.example.ui.DiagnosticsState
import com.example.ui.components.KianaGlassCard
import com.example.ui.components.LocalLuxury
import com.example.ui.components.protocolColor
import com.example.ui.theme.KianaTheme

private val SunsetBrush: Brush
    @Composable get() = if (com.example.ui.components.LocalLuxury.current) com.example.ui.components.GoldBrush
    else Brush.linearGradient(listOf(Color(0xFFFF8A2A), Color(0xFFFF2E63)))

@Composable
fun ServersScreen(
    profiles: List<ProxyProfileEntity>,
    activeProfileId: String?,
    diagnostics: DiagnosticsState,
    autoPingEnabled: Boolean,
    autoPingIntervalSec: Int,
    onSelect: (String) -> Unit,
    onAddClick: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onPasteClick: () -> Unit,
    onToggleAutoPing: () -> Unit,
    onSelectFastest: (ProxyProtocol?) -> Unit,
    onPingAll: (ProxyProtocol?) -> Unit,
    onPingSingle: (ProxyProfileEntity) -> Unit,
    onToggleFavorite: (ProxyProfileEntity) -> Unit,
    onEdit: (ProxyProfileEntity) -> Unit,
    onInspectJson: (ProxyProfileEntity) -> Unit,
    onCopyUri: (ProxyProfileEntity) -> Unit,
    onDuplicate: (ProxyProfileEntity) -> Unit,
    onDelete: (ProxyProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val kc = KianaTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var protocol by rememberSaveable { mutableStateOf<ProxyProtocol?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<ProxyProfileEntity?>(null) }

    val filtered = profiles.filter {
        (protocol == null || it.protocolEnum == protocol) &&
            (!favoritesOnly || it.isFavorite) &&
            (it.remark.contains(query, true) || it.address.contains(query, true) || it.protocol.contains(query, true))
    }
    val shown = when (sort) {
        1 -> filtered.sortedBy { it.latencyMs?.takeIf { ms -> ms > 0 } ?: Int.MAX_VALUE }
        2 -> filtered.sortedBy { it.remark.lowercase() }
        else -> filtered
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (LocalLuxury.current) {
            KianaGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("KIANA / NODES", color = kc.accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("نقاط اتصال", fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text("${shown.size} از ${profiles.size} سرور", fontSize = 12.sp, color = kc.textSecondary)
                    }
                    IconButton(onClick = onOpenQrScanner) { Icon(Icons.Rounded.QrCodeScanner, "اسکن QR", tint = kc.accent) }
                    IconButton(onClick = onPasteClick) { Icon(Icons.Rounded.ContentPaste, "چسباندن از کلیپ‌بورد", tint = kc.accent) }
                    IconButton(onClick = onAddClick) { Icon(Icons.Rounded.Add, "افزودن", tint = kc.accent) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("سرورها", fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("${shown.size} از ${profiles.size} کانفیگ", fontSize = 13.sp, color = kc.textSecondary)
                }
                IconButton(onClick = onOpenQrScanner) { Icon(Icons.Rounded.QrCodeScanner, "اسکن QR") }
                IconButton(onClick = onPasteClick) { Icon(Icons.Rounded.ContentPaste, "چسباندن از کلیپ‌بورد") }
                IconButton(onClick = onAddClick) { Icon(Icons.Rounded.Add, "افزودن") }
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("جستجوی نام، آدرس یا پروتکل") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            shape = CircleShape, modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(protocol == null, { protocol = null }, { Text("همه") })
            FilterChip(favoritesOnly, { favoritesOnly = !favoritesOnly }, { Text("★ محبوب") })
            profiles.map { it.protocolEnum }.distinct().forEach { p ->
                FilterChip(protocol == p, { protocol = p }, { Text(p.label) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ onSelectFastest(protocol) }, { Text("سریع‌ترین") }, leadingIcon = { Icon(Icons.Rounded.Bolt, null) })
            AssistChip(
                { onPingAll(protocol) },
                {
                    Text(
                        if (diagnostics.isBatchPinging) "${diagnostics.pingProgressDone}/${diagnostics.pingProgressTotal}"
                        else "تست همه"
                    )
                },
                enabled = !diagnostics.isBatchPinging
            )
            AssistChip({ sort = (sort + 1) % 3 }, { Text("ترتیب: " + listOf("پیش‌فرض", "پینگ", "نام")[sort]) })
            FilterChip(autoPingEnabled, onToggleAutoPing, { Text("پینگ خودکار ${autoPingIntervalSec}s") })
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (profiles.isEmpty()) "هنوز کانفیگی اضافه نکرده‌اید" else "نتیجه‌ای پیدا نشد", color = kc.textSecondary)
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(shown, key = { it.id }) { profile ->
                ServerTile(
                    profile = profile,
                    active = profile.id == activeProfileId,
                    onSelect = { onSelect(profile.id) },
                    onPing = { onPingSingle(profile) },
                    onFavorite = { onToggleFavorite(profile) },
                    actions = listOf(
                        "ویرایش" to { onEdit(profile) },
                        "کپی لینک" to { onCopyUri(profile) },
                        "مشاهدهٔ JSON" to { onInspectJson(profile) },
                        "تکثیر" to { onDuplicate(profile) },
                        "حذف" to { pendingDelete = profile }
                    )
                )
            }
        }
    }

    pendingDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف کانفیگ") },
            text = { Text("«${profile.remark}» حذف شود؟") },
            confirmButton = { TextButton({ onDelete(profile); pendingDelete = null }) { Text("حذف") } },
            dismissButton = { TextButton({ pendingDelete = null }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun ServerTile(
    profile: ProxyProfileEntity,
    active: Boolean,
    onSelect: () -> Unit,
    onPing: () -> Unit,
    onFavorite: () -> Unit,
    actions: List<Pair<String, () -> Unit>>
) {
    val kc = KianaTheme.colors
    var menu by remember { mutableStateOf(false) }
    val ink = if (active) Color.White else kc.textPrimary
    val ms = profile.latencyMs
    val pingColor = when {
        ms == null -> Color(0xFF80776B)
        ms < 150 -> Color(0xFF0B8F66)
        ms < 400 -> Color(0xFF9A6700)
        else -> Color(0xFFC62839)
    }
    if (LocalLuxury.current) {
        Surface(
            onClick = onSelect,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = if (active) kc.accentDim else kc.cardBase,
            border = androidx.compose.foundation.BorderStroke(
                if (active) 1.5.dp else 1.dp,
                if (active) kc.accent else kc.rim
            )
        ) {
            Row(
                Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                        .background(protocolColor(profile.protocolEnum).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        profile.protocolEnum.label.take(2),
                        color = protocolColor(profile.protocolEnum),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        profile.remark,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${profile.protocolEnum.label} · ${profile.address}",
                        color = kc.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    onClick = onPing,
                    shape = CircleShape,
                    color = if (ms == null) kc.cardElevated else pingColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        when {
                            ms != null -> "$ms ms"
                            profile.lastPingMethod.isNotBlank() -> "بی‌پاسخ"
                            else -> "تست"
                        },
                        color = if (ms == null) kc.textSecondary else pingColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (profile.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        "علاقه‌مندی",
                        tint = if (profile.isFavorite) kc.gold else kc.textMuted
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "گزینه‌ها", tint = kc.textSecondary) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        actions.forEach { (label, run) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; run() })
                        }
                    }
                }
            }
        }
    } else Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .then(if (active) Modifier.background(SunsetBrush) else Modifier.background(kc.cardBase))
            .clickable(onClick = onSelect).padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(profile.remark, color = ink, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${profile.protocolEnum.label} · ${profile.network}", color = ink, fontSize = 12.sp)
        }
        Surface(onClick = onPing, shape = CircleShape, color = Color.White) {
            Text(
                when {
                    ms != null -> "$ms ms"
                    profile.lastPingMethod.isNotBlank() -> "بی‌پاسخ"
                    else -> "تست"
                },
                color = pingColor, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        IconButton(onClick = onFavorite) {
            Icon(if (profile.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "علاقه‌مندی", tint = ink)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "گزینه‌ها", tint = ink) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                actions.forEach { (label, run) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; run() })
                }
            }
        }
    }
}
