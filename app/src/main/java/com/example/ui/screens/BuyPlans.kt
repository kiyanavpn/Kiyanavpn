package com.example.ui.screens

import android.content.ClipData
import androidx.compose.foundation.shape.CircleShape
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

private fun order(context: Context, url: String, message: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText("order", message))
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "برنامه‌ای برای باز کردن لینک پیدا نشد", Toast.LENGTH_LONG).show() }
}
