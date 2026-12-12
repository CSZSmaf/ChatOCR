package dev.scrolltext.app.ocr

import android.graphics.Bitmap
import dev.scrolltext.core.Box

/** Extend an OCR box only across adjacent strokes, leaving the original layout coordinates intact. */
internal fun Bitmap.proseCrop(box: Box): Box {
    val top = box.top.toInt().coerceIn(0, height)
    val h = box.bottom.toInt().coerceAtMost(height) - top
    if (h < 8 || box.width < h * 3) return box
    val limit = (h * 2.5).toInt()
    val band = IntArray(limit * h)
    fun extension(edge: Int, left: Boolean): Int {
        val w = minOf(limit, if (left) edge else width - edge)
        if (w <= 8) return 0
        getPixels(band, 0, w, if (left) edge - w else edge, top, w, h)
        var end = 0
        for (distance in 1..w) {
            val x = if (left) w - distance else distance - 1
            var low = 255
            var high = 0
            for (y in 0 until h) {
                val value = (band[y * w + x] ushr 8) and 255
                low = minOf(low, value)
                high = maxOf(high, value)
            }
            if (high - low >= 65) end = distance
            if (distance - end > h * .8) break
        }
        return if (end >= 5) end else 0
    }
    return box.copy(left = box.left - extension(box.left.toInt(), true),
        right = box.right + extension(box.right.toInt(), false))
}
