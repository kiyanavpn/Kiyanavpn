package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
        val accent = com.example.ui.theme.KianaTheme.colors.accent
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(
                "KIANA",
                style = TextStyle(
                    color = accent,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    letterSpacing = 4.sp
                )
            )
            Surface(
                modifier = Modifier.padding(start = 9.dp),
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.12f)
            ) {
                Text(
                    "VPN",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }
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
