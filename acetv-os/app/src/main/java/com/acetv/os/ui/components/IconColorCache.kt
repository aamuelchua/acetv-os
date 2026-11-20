package com.acetv.os.ui.components

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import java.util.concurrent.ConcurrentHashMap

/**
 * Samples and caches the dominant edge/brand colour of each app icon bitmap.
 * Used to blend icon tiles naturally into the wallpaper and cast an Apple TV-style
 * coloured ambient glow behind the focused tile.
 */
object IconColorCache {
    private val cache = ConcurrentHashMap<String, Color>()
    val NeutralFallback = Color(0xFF1E293B)

    fun extractOrCached(key: String, bitmap: Bitmap?): Color {
        cache[key]?.let { return it }
        if (bitmap == null || bitmap.width < 4 || bitmap.height < 4) return NeutralFallback

        val extracted = runCatching { sampleDominantEdgeColor(bitmap) }.getOrDefault(NeutralFallback)
        cache[key] = extracted
        return extracted
    }

    private fun sampleDominantEdgeColor(bmp: Bitmap): Color {
        val w = bmp.width
        val h = bmp.height
        val stepX = (w / 10).coerceAtLeast(1)
        val stepY = (h / 10).coerceAtLeast(1)

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L

        var satR = 0L
        var satG = 0L
        var satB = 0L
        var satCount = 0L

        fun inspect(x: Int, y: Int) {
            val px = bmp.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1))
            val a = (px ushr 24) and 0xFF
            if (a < 180) return
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)

            // Prefer colourful brand pixels over pure white/black edges when available
            if (maxC - minC > 28 && maxC > 40) {
                satR += r; satG += g; satB += b; satCount++
            }
            rSum += r; gSum += g; bSum += b; count++
        }

        // Sample perimeter edges first
        for (x in 0 until w step stepX) {
            inspect(x, 2)
            inspect(x, h - 3)
        }
        for (y in 0 until h step stepY) {
            inspect(2, y)
            inspect(w - 3, y)
        }
        // Also sample interior grid lightly to catch icons with transparent corners
        for (x in stepX until w - stepX step stepX * 2) {
            for (y in stepY until h - stepY step stepY * 2) {
                inspect(x, y)
            }
        }

        return when {
            satCount > 0 -> Color(
                red = (satR / satCount).toInt(),
                green = (satG / satCount).toInt(),
                blue = (satB / satCount).toInt()
            )
            count > 0 -> Color(
                red = (rSum / count).toInt(),
                green = (gSum / count).toInt(),
                blue = (bSum / count).toInt()
            )
            else -> NeutralFallback
        }
    }
}
