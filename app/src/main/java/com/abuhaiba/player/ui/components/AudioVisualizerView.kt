package com.abuhaiba.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.abuhaiba.player.data.VisualizerStyle
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun AudioVisualizerView(
    levels: List<Float>,
    style: VisualizerStyle,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(64.dp)
) {
    Canvas(modifier = modifier) {
        if (levels.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val count = levels.size

        when (style) {
            VisualizerStyle.BARS -> {
                val gap = w / (count * 2.2f)
                val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(3f)
                levels.forEachIndexed { idx, lvl ->
                    val barH = (lvl.coerceIn(0.08f, 1f) * h * 0.92f).coerceAtLeast(6f)
                    val x = idx * (barW + gap)
                    val y = (h - barH) / 2f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor)),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            VisualizerStyle.WAVE -> {
                val midY = h / 2f
                val pathTop = Path()
                val pathBot = Path()
                val stepX = w / (count - 1).coerceAtLeast(1)
                levels.forEachIndexed { idx, lvl ->
                    val x = idx * stepX
                    val amp = lvl.coerceIn(0.06f, 1f) * (h * 0.44f)
                    if (idx == 0) {
                        pathTop.moveTo(x, midY - amp)
                        pathBot.moveTo(x, midY + amp)
                    } else {
                        val prevX = (idx - 1) * stepX
                        val prevAmp = levels[idx - 1].coerceIn(0.06f, 1f) * (h * 0.44f)
                        val cx = (prevX + x) / 2f
                        pathTop.cubicTo(cx, midY - prevAmp, cx, midY - amp, x, midY - amp)
                        pathBot.cubicTo(cx, midY + prevAmp, cx, midY + amp, x, midY + amp)
                    }
                }
                drawPath(
                    path = pathTop,
                    brush = Brush.horizontalGradient(listOf(primaryColor, secondaryColor)),
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = pathBot,
                    brush = Brush.horizontalGradient(listOf(secondaryColor.copy(alpha = 0.6f), primaryColor.copy(alpha = 0.6f))),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }

            VisualizerStyle.CIRCULAR -> {
                val cx = w / 2f
                val cy = h / 2f
                val baseR = min(w, h) * 0.28f
                val maxExtra = min(w, h) * 0.22f
                levels.forEachIndexed { idx, lvl ->
                    val angle = (2.0 * Math.PI * idx) / count
                    val rOuter = baseR + lvl.coerceIn(0.08f, 1f) * maxExtra
                    val sx = cx + (baseR * cos(angle)).toFloat()
                    val sy = cy + (baseR * sin(angle)).toFloat()
                    val ex = cx + (rOuter * cos(angle)).toFloat()
                    val ey = cy + (rOuter * sin(angle)).toFloat()
                    drawLine(
                        color = if (idx % 2 == 0) primaryColor else secondaryColor,
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            VisualizerStyle.PARTICLES -> {
                val stepX = w / count.coerceAtLeast(1)
                levels.forEachIndexed { idx, lvl ->
                    val x = idx * stepX + stepX / 2f
                    val amp = lvl.coerceIn(0.08f, 1f)
                    val y = h - amp * h * 0.85f
                    val radius = 4f + amp * 7f
                    drawCircle(
                        color = if (idx % 2 == 0) primaryColor else secondaryColor,
                        radius = radius,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.28f),
                        radius = radius * 1.8f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}
