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
private val Sunset = Brush.linearGradient(listOf(Color(0xFFFF8A2A), Color(0xFFFF2E63)))

@Composable
fun StoreScreen() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable { mutableIntStateOf(2) }
    val plan = plans[selected]
    val gb = listOf(10, 20, 30, 50, 100)[selected]
    val price = listOf(250, 350, 480, 730, 999)[selected]
    // Saving compared with buying the same volume at the 10 GB rate (25 thousand per GB).
    val saving = 100 - price * 100 / (gb * 25)
    val message = "سلام، می‌خواهم اشتراک ${plan.size} گیگ کیانا را به مبلغ ${plan.price} هزار تومان بخرم."

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("فروشگاه", fontSize = 28.sp, fontWeight = FontWeight.Black)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Sunset).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("بستهٔ شما", color = Color.White)
            Text("${plan.size} گیگ", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black)
            Text("${plan.price} هزار تومان", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "هر گیگ ${plan.perGb} تومان" + if (saving > 0) " · ${saving}٪ به‌صرفه‌تر" else "",
                color = Color.White, fontSize = 13.sp
            )
        }
        plans.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index ->
                    val item = plans[index]
                    Surface(
                        onClick = { selected = index },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surface,
                        border = if (index == selected) BorderStroke(3.dp, Color(0xFFFF5A4F)) else null,
                        shadowElevation = 3.dp
                    ) {
                        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(item.tag, fontSize = 12.sp, color = colors.onSurfaceVariant)
                            Text("${item.size} گیگ", fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text("${item.price} هزار تومان", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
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
