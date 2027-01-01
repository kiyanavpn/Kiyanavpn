package com.example.ui.screens

import android.content.ClipData
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.KianaGlassCard
import com.example.ui.components.LocalLuxury
import com.example.ui.theme.KianaTheme

private data class Plan(val size: String, val price: String, val perGb: String, val tag: String = "")

private val plans = listOf(
    Plan("۱۰", "۲۵۰", "۲۵٬۰۰۰", "شروع"),
    Plan("۲۰", "۳۵۰", "۱۷٬۵۰۰", "روزمره"),
    Plan("۳۰", "۴۸۰", "۱۶٬۰۰۰", "محبوب"),
    Plan("۵۰", "۷۳۰", "۱۴٬۶۰۰", "حرفه‌ای"),
    Plan("۱۰۰", "۹۹۹", "۹٬۹۹۰", "اقتصادی و خانوادگی")
)
private val Sunset: Brush
    @Composable get() = if (com.example.ui.components.LocalLuxury.current) com.example.ui.components.GoldBrush
    else Brush.linearGradient(listOf(Color(0xFFFF8A2A), Color(0xFFFF2E63)))

@Composable
fun StoreScreen() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable { mutableIntStateOf(2) }
    val plan = plans[selected]
    val message = "سلام، می‌خواهم اشتراک ${plan.size} گیگ کیانا را به مبلغ ${plan.price} هزار تومان بخرم."

    if (LocalLuxury.current) {
        PremiumStoreScreen(
            selected = selected,
            onSelect = { selected = it },
            onBuyTelegram = { order(context, "https://t.me/chatvoyager", message) },
            onBuyWhatsApp = {
                order(context, "https://wa.me/989179082316?text=" + Uri.encode(message), message)
            },
            onBuySoroush = { order(context, "https://splus.ir/chatvoyager", message) }
        )
    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val dark = Brush.linearGradient(listOf(Color(0xFF231A4A), Color(0xFF4A1942)))
        val gold = Color(0xFFFFD27A)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(dark).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("✦ فروشگاه کیانا ✦", color = gold, fontWeight = FontWeight.Bold)
            Text("${plan.size} گیگ", color = Color.White, fontSize = 54.sp, fontWeight = FontWeight.Black)
            Box(Modifier.clip(CircleShape).background(Sunset).padding(horizontal = 22.dp, vertical = 8.dp)) {
                Text("${plan.price} هزار تومان", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            Text("هر گیگ ${plan.perGb} تومان", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        val accents = listOf(Color(0xFF3B82F6), Color(0xFF12B886), Color(0xFFFF5A4F), Color(0xFF8B5CF6), Color(0xFFD79B22))
        plans.forEachIndexed { index, item ->
            val chosen = index == selected
            val accent = accents[index]
            Surface(
                onClick = { selected = index },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = if (chosen) accent else colors.surface,
                shadowElevation = 4.dp
            ) {
                val ink = if (chosen) Color.White else colors.onSurface
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(54.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (chosen) Color.White else accent.copy(alpha = .16f)),
                        contentAlignment = Alignment.Center
                    ) { Text(item.size, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Black) }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("${item.size} گیگابایت", color = ink, fontWeight = FontWeight.Black)
                        Text(item.tag, color = ink, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${item.price} هزار", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text(if (chosen) "✓ انتخاب شد" else "تومان", color = ink, fontSize = 11.sp)
                    }
                }
            }
        }
        Button(
            onClick = { order(context, "https://t.me/chatvoyager", message) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = CircleShape
        ) { Text("خرید ${plan.size} گیگ در تلگرام", fontWeight = FontWeight.Black) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { order(context, "https://wa.me/989179082316?text=" + Uri.encode(message), message) },
                modifier = Modifier.weight(1f)
            ) { Text("واتساپ") }
            OutlinedButton(
                onClick = { order(context, "https://splus.ir/chatvoyager", message) },
                modifier = Modifier.weight(1f)
            ) { Text("سروش") }
        }
        Text(
            "متن سفارش کپی می‌شود. پشتیبانی: chatvoyager · 09179082316",
            color = colors.onSurfaceVariant, fontSize = 12.sp
        )
    }
}

@Composable
private fun PremiumStoreScreen(
    selected: Int,
    onSelect: (Int) -> Unit,
    onBuyTelegram: () -> Unit,
    onBuyWhatsApp: () -> Unit,
    onBuySoroush: () -> Unit
) {
    val colors = KianaTheme.colors
    val selectedPlan = plans[selected]

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        KianaGlassCard(cornerRadius = 28.dp, contentPadding = 20.dp) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("KIANA / STORE", color = colors.accent, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Text("پلن اینترنت شما", fontSize = 23.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp))
                    Text("حجم دلخواه را انتخاب کنید و برای سفارش پیام دهید.", color = colors.textSecondary, fontSize = 13.sp)
                }
                Icon(Icons.Rounded.ShoppingBag, null, tint = colors.accent, modifier = Modifier.size(32.dp))
            }
        }

        Text("انتخاب حجم", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(plans) { index, item ->
                val isSelected = index == selected
                Surface(
                    onClick = { onSelect(index) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) colors.accentDim else colors.cardBase,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSelected) colors.accent else colors.rim
                    )
                ) {
                    Column(
                        Modifier.width(124.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(item.tag, color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("${item.size} GB", fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text("${item.price} هزار تومان", fontSize = 12.sp, color = colors.textSecondary)
                        Text("هر GB: ${item.perGb}", fontSize = 10.sp, color = colors.textMuted)
                    }
                }
            }
        }

        KianaGlassCard(cornerRadius = 24.dp, contentPadding = 20.dp) {
            Text("پلن انتخاب‌شده", color = colors.textSecondary, fontSize = 13.sp)
            Row(
                Modifier.fillMaxWidth().padding(top = 5.dp),
                verticalAlignment = androidx.compose.ui.Alignment.Bottom
            ) {
                Text("${selectedPlan.size}", fontSize = 48.sp, fontWeight = FontWeight.Black, color = colors.accent)
                Text(" گیگابایت", modifier = Modifier.padding(start = 7.dp, bottom = 9.dp), fontWeight = FontWeight.Bold)
                Text(
                    "${selectedPlan.price} هزار تومان",
                    modifier = Modifier.weight(1f).padding(bottom = 9.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, null, tint = colors.gold, modifier = Modifier.size(18.dp))
                Text("هر گیگ ${selectedPlan.perGb} تومان", color = colors.textSecondary, fontSize = 12.sp)
            }
            Button(
                onClick = onBuyTelegram,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(52.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.ShoppingBag, null, modifier = Modifier.size(18.dp))
                Text("  سفارش در تلگرام", fontWeight = FontWeight.Bold)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onBuyWhatsApp, modifier = Modifier.weight(1f)) {
                    Text("واتساپ")
                }
                OutlinedButton(onClick = onBuySoroush, modifier = Modifier.weight(1f)) {
                    Text("سروش")
                }
            }
        }

        Text(
            "سفارش پس از بازشدن پیام‌رسان برای شما آماده می‌شود. پشتیبانی: chatvoyager · 09179082316",
            color = colors.textSecondary,
            fontSize = 12.sp
        )
    }
}

private fun order(context: Context, url: String, message: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText("order", message))
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "برنامه‌ای برای باز کردن لینک پیدا نشد", Toast.LENGTH_LONG).show() }
}
