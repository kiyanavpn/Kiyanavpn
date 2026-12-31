package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun KianaBrandBar() {
    if (LocalLuxury.current) {
        Text(
            "◆  K I A N A  ◆\nPRIVATE CLUB",
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(vertical = 8.dp),
            textAlign = TextAlign.Center, lineHeight = 24.sp,
            style = TextStyle(color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        )
        return
    }
    Text(
        "KIANA",
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(vertical = 8.dp),
        textAlign = TextAlign.Center,
        style = TextStyle(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFF8A2A), Color(0xFFFF2E63), Color(0xFF8B5CF6), Color(0xFF12B886))),
            fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = 10.sp
        )
    )
}
