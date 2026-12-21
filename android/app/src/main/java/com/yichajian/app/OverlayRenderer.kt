package com.yichajian.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.max
import kotlin.math.min

/**
 * 原位覆盖：在 OCR 的每行包围框里，用框内主色铺底，再按底色亮度选黑/白字写中文。
 */
object OverlayRenderer {

    fun render(source: Bitmap, items: List<Pair<OcrLine, String>>): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((line, zhIn) in items) {
            val b = line.box ?: continue
            val zh = zhIn.trim()
            if (zh.isEmpty() || b.width() < 10 || b.height() < 10) continue
            val bg = dominantColor(source, b)
            val lum = (0.299 * Color.red(bg) + 0.587 * Color.green(bg) + 0.114 * Color.blue(bg)).toFloat()
            val textColor = if (lum > 150f) Color.rgb(24, 34, 32) else Color.WHITE
            fill.style = Paint.Style.FILL
            fill.color = bg
            val rad = min(b.width(), b.height()) * 0.08f
            canvas.drawRoundRect(RectF(b), rad, rad, fill)
            drawText(canvas, zh, b, textColor)
        }
        return out
    }

    /** 框内出现最多的颜色（量化为 8 级），返平均值；一般就是纸张/背景色。 */
    private fun dominantColor(bmp: Bitmap, box: Rect): Int {
        val left = max(0, box.left); val top = max(0, box.top)
        val right = min(bmp.width, box.right); val bottom = min(bmp.height, box.bottom)
        val w = right - left; val h = bottom - top
        if (w <= 0 || h <= 0) return Color.WHITE
        val step = max(1, min(w, h) / 24)
        val counts = IntArray(512); val rs = IntArray(512); val gs = IntArray(512); val bs = IntArray(512)
        var y = top
        while (y < bottom) {
            var x = left
            while (x < right) {
                val p = bmp.getPixel(x, y)
                val r = Color.red(p); val g = Color.green(p); val bl = Color.blue(p)
                val key = (r / 32) * 64 + (g / 32) * 8 + (bl / 32)
                counts[key]++; rs[key] += r; gs[key] += g; bs[key] += bl
                x += step
            }
            y += step
        }
        var best = 0
        for (k in 1 until 512) if (counts[k] > counts[best]) best = k
        if (counts[best] == 0) return Color.WHITE
        return Color.rgb(rs[best] / counts[best], gs[best] / counts[best], bs[best] / counts[best])
    }

    private fun drawText(canvas: Canvas, text: String, box: Rect, color: Int) {
        val w = box.width().toFloat(); val h = box.height().toFloat()
        val pad = max(2f, min(w, h) * 0.06f)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.color = color
        if (h > w * 1.4f && text.length >= 2) {
            val chars = text.filter { !it.isWhitespace() }
            val n = chars.length
            if (n == 0) return
            val step = (h - 2 * pad) / n
            var size = min(w * 0.82f, step * 0.92f)
            if (size < 6f) size = 6f
            tp.textSize = size
            tp.textAlign = Paint.Align.CENTER
            val fm = tp.fontMetrics
            for (i in 0 until n) {
                val cy = box.top + pad + step * (i + 0.5f)
                val base = cy - (fm.ascent + fm.descent) / 2f
                canvas.drawText(chars[i].toString(), box.left + w / 2f, base, tp)
            }
            return
        }
        val availW = max(1, (w - 2 * pad).toInt())
        val availH = h - 2 * pad
        var size = min(h * 0.72f, w * 0.62f)
        var chosen: StaticLayout? = null
        var s = size
        while (s >= 7f) {
            tp.textSize = s
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, availW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.0f)
                .build()
            if (layout.height <= availH) { chosen = layout; break }
            s *= 0.88f
        }
        if (chosen == null) {
            tp.textSize = 7f
            chosen = StaticLayout.Builder.obtain(text, 0, text.length, tp, availW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .build()
        }
        canvas.save()
        canvas.translate(box.left + pad, box.top + pad + max(0f, (availH - chosen.height) / 2f))
        chosen.draw(canvas)
        canvas.restore()
    }
}
