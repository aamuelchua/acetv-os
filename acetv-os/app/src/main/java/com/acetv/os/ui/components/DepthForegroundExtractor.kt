package com.acetv.os.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Extracts a real feathered foreground mask from the active wallpaper bitmap
 * (e.g. mountain ridges, pine treetops, desert dunes, or foreground subjects)
 * so the Apple Depth Clock sits naturally *behind* the actual wallpaper foreground.
 */
object DepthForegroundExtractor {
    private val cache = ConcurrentHashMap<String, Bitmap>()

    suspend fun extractForeground(
        context: Context,
        cacheKey: String,
        model: Any
    ): Bitmap? {
        cache[cacheKey]?.let { return it }

        return withContext(Dispatchers.Default) {
            runCatching {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(model)
                    .size(720, 405)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
                val src = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                val fg = buildForegroundOverlay(src)
                if (fg != null) cache[cacheKey] = fg
                fg
            }.getOrNull()
        }
    }

    private fun buildForegroundOverlay(src: Bitmap): Bitmap? {
        val w = src.width
        val h = src.height
        if (w < 32 || h < 32) return null

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // 1) Estimate sky / upper-background reference colour per column from top 12%
        val sampleRows = (h * 0.12f).toInt().coerceAtLeast(4)
        val skyR = FloatArray(w)
        val skyG = FloatArray(w)
        val skyB = FloatArray(w)

        for (x in 0 until w) {
            var sr = 0f; var sg = 0f; var sb = 0f
            for (y in 0 until sampleRows) {
                val px = pixels[y * w + x]
                sr += AndroidColor.red(px)
                sg += AndroidColor.green(px)
                sb += AndroidColor.blue(px)
            }
            skyR[x] = sr / sampleRows
            skyG[x] = sg / sampleRows
            skyB[x] = sb / sampleRows
        }

        // 2) For each column, scan downwards from y = 12% to find where the foreground begins
        val startY = (h * 0.14f).toInt()
        val maxY = (h * 0.72f).toInt()
        val rawHorizon = IntArray(w) { (h * 0.48f).toInt() }

        for (x in 0 until w) {
            val br = skyR[x]; val bg = skyG[x]; val bb = skyB[x]
            val skyLum = 0.299f * br + 0.587f * bg + 0.114f * bb
            var foundY = maxY
            for (y in startY until maxY) {
                val px = pixels[y * w + x]
                val r = AndroidColor.red(px).toFloat()
                val g = AndroidColor.green(px).toFloat()
                val b = AndroidColor.blue(px).toFloat()
                val dr = r - br; val dg = g - bg; val db = b - bb
                val colorDist = sqrt(dr * dr + dg * dg + db * db)
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val lumDiff = abs(skyLum - lum)

                // Strong colour divergence OR darker foreground ridge/treeline
                if (colorDist > 42f || (lum < skyLum - 26f && lumDiff > 26f)) {
                    foundY = y
                    break
                }
            }
            rawHorizon[x] = foundY
        }

        // 3) Smooth the detected foreground silhouette horizontally to avoid pixel jitter
        val smoothHorizon = IntArray(w)
        val radius = 6
        for (x in 0 until w) {
            var sum = 0
            var cnt = 0
            for (dx in -radius..radius) {
                val nx = (x + dx).coerceIn(0, w - 1)
                sum += rawHorizon[nx]
                cnt++
            }
            smoothHorizon[x] = sum / cnt
        }

        // 4) Build transparent-sky / real-foreground bitmap with soft 14px feathered edge
        val outPixels = IntArray(w * h)
        val feather = 14
        for (x in 0 until w) {
            val edgeY = smoothHorizon[x]
            for (y in 0 until h) {
                val idx = y * w + x
                val px = pixels[idx]
                val alpha = when {
                    y < edgeY - feather -> 0
                    y >= edgeY + feather -> 255
                    else -> {
                        val t = (y - (edgeY - feather)).toFloat() / (feather * 2f)
                        (t * t * (3f - 2f * t) * 255f).toInt().coerceIn(0, 255)
                    }
                }
                outPixels[idx] = (alpha shl 24) or (px and 0x00FFFFFF)
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }
}
