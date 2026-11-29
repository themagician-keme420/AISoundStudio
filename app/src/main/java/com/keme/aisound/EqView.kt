package com.keme.aisound

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

class EqView(c: Context) : View(c) {
    var gains = FloatArray(6)
        set(v) { field = v; invalidate() }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF39FF9A.toInt(); strokeWidth = 6f; style = Paint.Style.STROKE
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x2239FF9A; style = Paint.Style.FILL
    }
    private val grid = Paint().apply { color = 0x33FFFFFF; strokeWidth = 2f }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        cv.drawLine(0f, h / 2, w, h / 2, grid)
        val xs = FloatArray(6) { w * (0.08f + 0.84f * it / 5f) }
        val ys = FloatArray(6) { h / 2 - gains[it] / 12f * (h / 2 - 12f) }
        val path = Path()
        path.moveTo(xs[0], ys[0])
        for (i in 1..5) {
            val mx = (xs[i - 1] + xs[i]) / 2
            path.cubicTo(mx, ys[i - 1], mx, ys[i], xs[i], ys[i])
        }
        val fp = Path(path)
        fp.lineTo(xs[5], h / 2)
        fp.lineTo(xs[0], h / 2)
        fp.close()
        cv.drawPath(fp, fill)
        cv.drawPath(path, line)
        for (i in 0..5) cv.drawCircle(xs[i], ys[i], 9f, dot)
    }
}
