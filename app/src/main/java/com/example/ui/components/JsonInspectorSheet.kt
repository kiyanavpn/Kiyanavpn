package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.QrCodeUtils
import com.example.data.model.ProxyProfileEntity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KianaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsonInspectorSheet(
    profile: ProxyProfileEntity,
    generatedJson: String,
    shareUri: String,
    onCopy: (text: String, label: String) -> Unit,
    onShare: (text: String) -> Unit,
    onDismiss: () -> Unit
) {
    val kc = KianaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) }

    val highlightedJson = remember(generatedJson, kc) {
        buildAnnotatedString {
            append(generatedJson)
            val keyRegex = Regex(""""[^"]+"(?=\s*:)""")
            val strRegex = Regex(""":\s*"[^"]*"""")
            val boolRegex = Regex("""\b(true|false|null)\b""")
            keyRegex.findAll(generatedJson).forEach {
                addStyle(SpanStyle(color = kc.cyan), it.range.first, it.range.last + 1)
            }
            strRegex.findAll(generatedJson).forEach {
                val quoteStart = generatedJson.indexOf('"', it.range.first)
                if (quoteStart >= 0) {
                    addStyle(SpanStyle(color = kc.accent), quoteStart, it.range.last + 1)
                }
            }
            boolRegex.findAll(generatedJson).forEach {
                addStyle(SpanStyle(color = kc.gold), it.range.first, it.range.last + 1)
            }
        }
    }

    val qrBitmap = remember(shareUri) {
        QrCodeUtils.generateQrBitmap(shareUri, sizePx = 560)
    }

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
                text = "بازرس کانفیگ Xray · ${profile.remark}",
                style = MaterialTheme.typography.titleMedium,
                color = kc.textPrimary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(10.dp))

            SecondaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Xray JSON") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("لینک اشتراک") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("کد QR") })
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (tab == 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White)
                                .border(2.dp, kc.accent.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .padding(14.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "کد QR کانفیگ ${profile.remark}",
                                modifier = Modifier.size(220.dp)
                            )
                        }
                    } else {
                        Text("خطا در تولید کد QR", color = kc.danger)
                    }
                }
                Text(
                    text = "این کد را با گوشی دیگر در کیانا VPN اسکن کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = kc.textSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(kc.cardBase)
                        .border(1.dp, kc.rim, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = if (tab == 0) highlightedJson else AnnotatedString(shareUri),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = kc.textPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val activeText = if (tab == 0) generatedJson else shareUri
                Button(
                    onClick = { onCopy(activeText, if (tab == 0) "JSON" else "لینک") },
                    colors = ButtonDefaults.buttonColors(containerColor = kc.accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("کپی")
                }
                OutlinedButton(
                    onClick = { onShare(activeText) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اشتراک‌گذاری")
                }
            }
        }
    }
}
