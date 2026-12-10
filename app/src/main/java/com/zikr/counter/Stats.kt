package com.zikr.counter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import java.util.Calendar

object Stats {

    private val names = arrayOf("ح", "ن", "ث", "ر", "خ", "ج", "س")

    private fun sp(c: Context) = c.getSharedPreferences("zikr_stats", Context.MODE_PRIVATE)

    private fun key(offset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        val v = cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 +
                cal.get(Calendar.DAY_OF_MONTH)
        return "d" + v
    }

    fun add(c: Context, n: Int) {
        val s = sp(c)
        val k = key(0)
        s.edit()
            .putInt(k, maxOf(0, s.getInt(k, 0) + n))
            .putInt("total", maxOf(0, s.getInt("total", 0) + n))
            .apply()
    }

    fun day(c: Context, offset: Int): Int = sp(c).getInt(key(offset), 0)

    fun today(c: Context): Int = day(c, 0)

    fun sum(c: Context, days: Int): Int {
        var t = 0
        for (i in 0 until days) t += day(c, i)
        return t
    }

    fun total(c: Context): Int = sp(c).getInt("total", 0)

    fun streak(c: Context, min: Int): Int {
        val m = maxOf(1, min)
        var i = if (day(c, 0) >= m) 0 else 1
        var n = 0
        while (i < 400 && day(c, i) >= m) {
            n++
            i++
        }
        val s = sp(c)
        if (n > s.getInt("best", 0)) s.edit().putInt("best", n).apply()
        return n
    }

    fun best(c: Context): Int = sp(c).getInt("best", 0)

    fun last(c: Context, n: Int): IntArray {
        val out = IntArray(n)
        for (i in 0 until n) out[i] = day(c, n - 1 - i)
        return out
    }

    private fun label(offset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return names[cal.get(Calendar.DAY_OF_WEEK) - 1]
    }

    fun labels(n: Int): Array<String> = Array(n) { i -> label(n - 1 - i) }
}

class BarsView(
    ctx: Context,
    private val vals: IntArray,
    private val labels: Array<String>,
    private val barColor: Int,
    private val todayColor: Int,
    private val textColor: Int,
    private val subColor: Int,
    private val face: Typeface
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val n = vals.size
        if (n == 0) return
        val mx = maxOf(1, vals.maxOrNull() ?: 1)
        val slot = w / n
        val bw = slot * 0.5f
        val top = 20f * d
        val bottom = h - 24f * d
        paint.typeface = face
        paint.textAlign = Paint.Align.CENTER
        for (i in 0 until n) {
            val cx = slot * i + slot / 2f
            val bh = maxOf((bottom - top) * vals[i] / mx, 3f * d)
            rect.set(cx - bw / 2f, bottom - bh, cx + bw / 2f, bottom)
            paint.color = if (i == n - 1) todayColor else barColor
            canvas.drawRoundRect(rect, 6f * d, 6f * d, paint)
            paint.color = textColor
            paint.textSize = 11f * d
            canvas.drawText(vals[i].toString(), cx, rect.top - 5f * d, paint)
            paint.color = subColor
            paint.textSize = 12f * d
            canvas.drawText(labels[i], cx, h - 6f * d, paint)
        }
    }
}
