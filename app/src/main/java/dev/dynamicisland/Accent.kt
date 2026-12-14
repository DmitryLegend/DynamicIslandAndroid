package dev.dynamicisland

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color

/**
 * Dominant saturated color of the cover, like CoverPalette.cs on Windows.
 * Small and dependency-free: scan a 16x16 version and keep the most vivid pixel.
 */
fun accentOf(bitmap: Bitmap?): Color {
    if (bitmap == null || bitmap.width == 0 || bitmap.height == 0) return Color.White
    val small = Bitmap.createScaledBitmap(bitmap, 16, 16, false)
    var best = Color.White
    var bestScore = 0f
    try {
        for (y in 0 until small.height) {
            for (x in 0 until small.width) {
                val pixel = small.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                val saturation = if (max == 0) 0f else (max - min) / max.toFloat()
                val score = saturation * (max / 255f)
                if (score > bestScore) {
                    bestScore = score
                    best = Color(r, g, b)
                }
            }
        }
    } finally {
        if (small !== bitmap) small.recycle()
    }
    return if (bestScore < 0.15f) Color.White else best
}
