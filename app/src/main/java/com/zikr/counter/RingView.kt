package com.zikr.counter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

class RingView(
    c: Context,
    private val prog: Float,
    private val label: String,
    private val fg: Int,
    private val track: Int,
    private val face: Typeface
) : View(c) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    override fun onDraw(cv: Canvas) {
        val s = Math.min(width, height).toFloat()
        val st = s * 0.11f
        r.set(st / 2, st / 2, s - st / 2, s - st / 2)
        p.style = Paint.Style.STROKE
        p.strokeWidth = st
        p.strokeCap = Paint.Cap.ROUND
        p.color = track
        cv.drawArc(r, -90f, 360f, false, p)
        if (prog > 0f) {
            p.color = fg
            cv.drawArc(r, -90f, 360f * prog, false, p)
        }
        p.style = Paint.Style.FILL
        p.color = fg
        p.typeface = face
        p.textAlign = Paint.Align.CENTER
        p.textSize = s * 0.27f
        cv.drawText(label, s / 2, s / 2 + p.textSize * 0.35f, p)
    }
}
