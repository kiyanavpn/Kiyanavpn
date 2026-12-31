package com.example.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalLuxury = staticCompositionLocalOf { false }
val Gold = Color(0xFFD9B76A)
val GoldBrush = Brush.linearGradient(listOf(Color(0xFF7A5A1E), Color(0xFFC9A24E), Color(0xFF8A6822)))

/** Luxury bottom bar: black plate, gold hairline and a raised diamond that connects. */
@Composable
fun LuxNavBar(
    items: List<Triple<String, Boolean, () -> Unit>>,
    tags: List<String>,
    connected: Boolean,
    onPower: () -> Unit
) {
    Box(Modifier.fillMaxWidth().background(Color(0xFF070605)).navigationBarsPadding().height(84.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(GoldBrush))
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, (label, selected, open) ->
                if (i == 2) Spacer(Modifier.width(86.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable(onClick = open).testTag(tags[i]),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(if (selected) "◆" else "◇", color = Gold, fontSize = 16.sp)
                    Text(label, color = if (selected) Gold else Color(0xFF9A8F7A), fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Black else FontWeight.Normal)
                }
            }
        }
        Box(
            Modifier.align(Alignment.Center).size(68.dp).clip(CutCornerShape(34.dp))
                .background(if (connected) GoldBrush else Brush.linearGradient(listOf(Color(0xFF2A241A), Color(0xFF151209))))
                .border(2.dp, Gold, CutCornerShape(34.dp)).clickable(onClick = onPower),
            contentAlignment = Alignment.Center
        ) { Text("⏻", color = Color.White, fontSize = 28.sp) }
    }
}
