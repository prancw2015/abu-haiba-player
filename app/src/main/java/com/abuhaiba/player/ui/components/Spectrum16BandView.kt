package com.abuhaiba.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BAND_LABELS_16 = listOf(
    "32", "64", "125", "250", "400", "630", "1k", "1.6k",
    "2.5k", "4k", "6.3k", "8k", "10k", "12k", "14k", "16k"
)

@Composable
fun Spectrum16BandView(
    bands16: List<Float>,
    isRealFftActive: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onRequestRealFft: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.06f) } } }

    LaunchedEffect(bands16) {
        for (i in 0 until minOf(16, bands16.size)) {
            val v = bands16[i].coerceIn(0.05f, 1f)
            if (v >= peaks[i]) {
                peaks[i] = v
            } else {
                peaks[i] = (peaks[i] - 0.025f).coerceAtLeast(v)
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF070B14)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سبكترم 16 باند (Spectrum)",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isRealFftActive) primaryColor.copy(alpha = 0.22f)
                            else Color(0xFFF59E0B).copy(alpha = 0.22f)
                        )
                        .clickable(enabled = !isRealFftActive && onRequestRealFft != null) {
                            onRequestRealFft?.invoke()
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isRealFftActive) "تحليل مباشر حقيقي ●" else "تفعيل التحليل الحقيقي",
                        color = if (isRealFftActive) primaryColor else Color(0xFFFBBF24),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
            ) {
                val count = 16
                val w = size.width
                val h = size.height
                val gap = w / (count * 3.4f)
                val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(4f)

                // Subtle horizontal dB grid lines
                for (g in 1..3) {
                    val gy = h * (g / 4f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f
                    )
                }

                for (i in 0 until count) {
                    val level = bands16.getOrElse(i) { 0.06f }.coerceIn(0.05f, 1f)
                    val peak = peaks.getOrElse(i) { level }.coerceIn(0.05f, 1f)
                    val x = i * (barW + gap)
                    val barH = level * (h - 8f)
                    val y = h - barH

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFF43F5E), secondaryColor, primaryColor),
                            startY = 0f,
                            endY = h
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 3f, barW / 3f)
                    )

                    // Falling peak-hold cap
                    val peakY = (h - peak * (h - 8f) - 4f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.92f),
                        topLeft = Offset(x, peakY),
                        size = Size(barW, 3.5f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BAND_LABELS_16.forEach { lbl ->
                    Text(
                        text = lbl,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 6.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
