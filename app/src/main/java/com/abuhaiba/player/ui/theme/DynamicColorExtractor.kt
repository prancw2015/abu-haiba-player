package com.abuhaiba.player.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class ExtractedArtColors(
    val primary: Color,
    val secondary: Color,
    val backgroundTint: Color
)

object DynamicColorExtractor {
    private val cache = LinkedHashMap<String, ExtractedArtColors>(32)

    suspend fun extractFromUri(context: Context, uriString: String?): ExtractedArtColors? {
        if (uriString.isNullOrBlank()) return null
        synchronized(cache) {
            cache[uriString]?.let { return it }
        }
        return withContext(Dispatchers.IO) {
            val result = runCatching {
                val uri = Uri.parse(uriString)
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@runCatching null
                val scaled = Bitmap.createScaledBitmap(bmp, 40, 40, true)
                if (scaled != bmp) bmp.recycle()
                val colors = computeVibrantColors(scaled)
                scaled.recycle()
                colors
            }.getOrNull()
            if (result != null) {
                synchronized(cache) {
                    if (cache.size >= 40) {
                        val firstKey = cache.keys.firstOrNull()
                        if (firstKey != null) cache.remove(firstKey)
                    }
                    cache[uriString] = result
                }
            }
            result
        }
    }

    private fun computeVibrantColors(bitmap: Bitmap): ExtractedArtColors {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        // Bucket hue into 18 bins (20 degrees each) weighted by saturation & mid-brightness
        val binWeight = FloatArray(18)
        val binR = FloatArray(18)
        val binG = FloatArray(18)
        val binB = FloatArray(18)
        val hsv = FloatArray(3)

        var avgR = 0f
        var avgG = 0f
        var avgB = 0f
        var count = 0

        for (px in pixels) {
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            avgR += r; avgG += g; avgB += b; count++

            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val valBr = hsv[2]
            if (sat > 0.18f && valBr > 0.18f && valBr < 0.96f) {
                val bin = ((hue / 20f).toInt()).coerceIn(0, 17)
                val w = sat * (1f - kotlin.math.abs(valBr - 0.62f))
                binWeight[bin] += w
                binR[bin] += r * w
                binG[bin] += g * w
                binB[bin] += b * w
            }
        }

        var bestBin = 0
        var secondBin = 1
        for (i in 0 until 18) {
            if (binWeight[i] > binWeight[bestBin]) {
                secondBin = bestBin
                bestBin = i
            } else if (i != bestBin && binWeight[i] > binWeight[secondBin]) {
                secondBin = i
            }
        }

        val primary = if (binWeight[bestBin] > 0.5f) {
            val w = binWeight[bestBin]
            boostSaturation((binR[bestBin] / w).toInt(), (binG[bestBin] / w).toInt(), (binB[bestBin] / w).toInt())
        } else {
            val c = max(1, count)
            boostSaturation((avgR / c).toInt(), (avgG / c).toInt(), (avgB / c).toInt())
        }

        val secondary = if (binWeight[secondBin] > 0.4f && secondBin != bestBin) {
            val w = binWeight[secondBin]
            boostSaturation((binR[secondBin] / w).toInt(), (binG[secondBin] / w).toInt(), (binB[secondBin] / w).toInt())
        } else {
            Color(
                red = min(1f, primary.red * 0.75f + 0.25f),
                green = min(1f, primary.green * 0.65f + 0.15f),
                blue = min(1f, primary.blue * 0.85f + 0.25f)
            )
        }

        val bgTint = Color(
            red = primary.red * 0.18f + 0.03f,
            green = primary.green * 0.18f + 0.04f,
            blue = primary.blue * 0.18f + 0.06f
        )

        return ExtractedArtColors(primary = primary, secondary = secondary, backgroundTint = bgTint)
    }

    private fun boostSaturation(r: Int, g: Int, b: Int): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), hsv)
        hsv[1] = hsv[1].coerceIn(0.45f, 0.88f)
        hsv[2] = hsv[2].coerceIn(0.62f, 0.94f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
