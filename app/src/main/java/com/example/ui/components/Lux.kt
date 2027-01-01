package com.example.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KianaTheme

val LocalLuxury = staticCompositionLocalOf { false }
val GoldBrush: androidx.compose.ui.graphics.Brush
    @Composable get() = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(KianaTheme.colors.accent, KianaTheme.colors.accent.copy(alpha = 0.78f))
    )

@Composable
fun LuxNavBar(
    items: List<Triple<String, Boolean, () -> Unit>>,
    tags: List<String>,
    connected: Boolean,
    onPower: () -> Unit
) {
    val colors = KianaTheme.colors
    val icons = listOf(
        Icons.Rounded.Home,
        Icons.Rounded.Storage,
        Icons.Rounded.ShoppingBag,
        Icons.Rounded.Settings
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.cardBase,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.rim)
    ) {
        Row(
            Modifier.fillMaxWidth().height(68.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, (label, selected, open) ->
                if (i == 2) {
                    Surface(
                        onClick = onPower,
                        modifier = Modifier.weight(1f).size(46.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = if (connected) colors.accent else colors.cardElevated
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (connected) "قطع اتصال" else "اتصال",
                                tint = if (connected) Color.White else colors.accent,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
                Surface(
                    onClick = open,
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag(tags[i]),
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) colors.accent.copy(alpha = 0.13f) else Color.Transparent
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            icons.getOrElse(i) { Icons.Rounded.Home },
                            contentDescription = label,
                            tint = if (selected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            label,
                            color = if (selected) colors.accent else colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
