package com.zikr.counter

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View

class Bars2View(
    ctx: Context,
    private val vals: IntArray,
    private val labels: Array<String>,
    private val c1: Int,
    private val c2: Int,
    private val todayC: Int,
    private val textC: Int,
    private val subC: Int,
    private val lineC: Int,
    private val face: Typeface,
    private val goal: Int,
    private val every: Int
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val n = vals.size
        if (n == 0) return
        var mx = 1
        for (v in vals) if (v > mx) mx = v
        if (goal > mx) mx = goal
        val top = 22f * d
        val bottom = h - 26f * d
        val slot = w / n
        val bw = minOf(slot * 0.62f, 28f * d)
        paint.typeface = face

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f * d
        paint.color = lineC
        for (k in 0..2) {
            val y = top + (bottom - top) * k / 2f
            canvas.drawLine(0f, y, w, y, paint)
        }
        if (goal > 0) {
            val y = bottom - (bottom - top) * goal / mx
            paint.color = todayC
            paint.pathEffect = DashPathEffect(floatArrayOf(10f * d, 8f * d), 0f)
            canvas.drawLine(0f, y, w, y, paint)
            paint.pathEffect = null
        }

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        for (i in 0 until n) {
            val cx = slot * i + slot / 2f
            val bh = maxOf((bottom - top) * vals[i] / mx, 4f * d)
            rect.set(cx - bw / 2f, bottom - bh, cx + bw / 2f, bottom)
            val top1 = if (i == n - 1) todayC else c1
            paint.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, top1, c2, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, 7f * d, 7f * d, paint)
            paint.shader = null
            if (n <= 10 && vals[i] > 0) {
                paint.color = textC
                paint.textSize = 11f * d
                canvas.drawText(vals[i].toString(), cx, rect.top - 5f * d, paint)
            }
            if (i % every == 0 || i == n - 1) {
                paint.color = subC
                paint.textSize = 11.5f * d
                canvas.drawText(labels[i], cx, h - 7f * d, paint)
            }
        }
    }
}

class HeatView(
    ctx: Context,
    private val vals: IntArray,
    private val days: Array<String>,
    private val emptyC: Int,
    private val fullC: Int,
    private val ringC: Int,
    private val subC: Int,
    private val face: Typeface
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val rows = (vals.size + 6) / 7
        setMeasuredDimension(w, (rows * (w / 7f)).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cell = width / 7f
        var mx = 1
        for (v in vals) if (v > mx) mx = v
        paint.typeface = face
        paint.textAlign = Paint.Align.CENTER
        val gap = 3f * d
        for (i in vals.indices) {
            val r = i / 7
            val c = i % 7
            rect.set(c * cell + gap, r * cell + gap, (c + 1) * cell - gap, (r + 1) * cell - gap)
            paint.style = Paint.Style.FILL
            if (vals[i] == 0) {
                paint.color = emptyC
            } else {
                val level = 0.3f + 0.7f * vals[i] / mx
                paint.color = fullC
                paint.alpha = (255 * level).toInt()
            }
            canvas.drawRoundRect(rect, 9f * d, 9f * d, paint)
            paint.alpha = 255
            paint.color = if (vals[i] > 0 && vals[i] * 2 > mx) 0xFFFFFFFF.toInt() else subC
            paint.textSize = 11f * d
            canvas.drawText(days[i], rect.centerX(), rect.centerY() + 4f * d, paint)
            if (i == vals.size - 1) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * d
                paint.color = ringC
                canvas.drawRoundRect(rect, 9f * d, 9f * d, paint)
            }
        }
    }
}

class WeekStrip(
    ctx: Context,
    private val done: BooleanArray,
    private val labels: Array<String>,
    private val onC: Int,
    private val offC: Int,
    private val ringC: Int,
    private val textC: Int,
    private val checkC: Int,
    private val face: Typeface
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val n = done.size
        val slot = w / n
        val r = minOf(slot * 0.34f, 17f * d)
        val cy = r + 4f * d
        paint.typeface = face
        paint.textAlign = Paint.Align.CENTER
        for (i in 0 until n) {
            val cx = slot * i + slot / 2f
            paint.style = Paint.Style.FILL
            paint.color = if (done[i]) onC else offC
            canvas.drawCircle(cx, cy, r, paint)
            if (done[i]) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.4f * d
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                paint.color = checkC
                path.reset()
                path.moveTo(cx - r * 0.42f, cy + r * 0.02f)
                path.lineTo(cx - r * 0.1f, cy + r * 0.34f)
                path.lineTo(cx + r * 0.46f, cy - r * 0.3f)
                canvas.drawPath(path, paint)
            }
            if (i == n - 1) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f * d
                paint.color = ringC
                canvas.drawCircle(cx, cy, r + 4f * d, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = textC
            paint.textSize = 11f * d
            canvas.drawText(labels[i], cx, cy + r + 17f * d, paint)
        }
    }
}

class LineBar(
    ctx: Context,
    private val frac: Float,
    private val trackC: Int,
    private val fillC: Int
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        paint.color = trackC
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, paint)
        val f = frac.coerceIn(0f, 1f)
        if (f > 0f) {
            paint.color = fillC
            rect.set(0f, 0f, maxOf(w * f, h), h)
            canvas.drawRoundRect(rect, h / 2f, h / 2f, paint)
        }
    }
}
