package com.zikr.counter

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import java.util.Random

// phase: 0 night, 1 dawn, 2 day, 3 afternoon, 4 dusk
class MosqueDrawable(
    private val phase: Int,
    private val ground: Float,
    private val d: Float,
    private val radius: Float
) : Drawable() {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tops = intArrayOf(
        Color.rgb(6, 12, 36), Color.rgb(27, 42, 94), Color.rgb(31, 111, 181),
        Color.rgb(47, 107, 168), Color.rgb(42, 33, 96)
    )
    private val bots = intArrayOf(
        Color.rgb(27, 43, 92), Color.rgb(232, 138, 90), Color.rgb(111, 189, 232),
        Color.rgb(242, 177, 96), Color.rgb(226, 104, 60)
    )

    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val clip = Path()
        clip.addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW)
        c.save()
        c.translate(bounds.left.toFloat(), bounds.top.toFloat())
        c.clipPath(clip)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h - ground, tops[phase], bots[phase], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        if (phase == 2 || phase == 3) {
            sun(c, w)
        } else {
            stars(c, w, h)
            moon(c, w)
        }
        mosque(c, w, h)
        c.restore()
    }

    private fun sun(c: Canvas, w: Float) {
        val cx = w * 0.16f
        val cy = if (phase == 2) 76f * d else 128f * d
        val r = 15f * d
        p.shader = RadialGradient(
            cx, cy, r * 3.4f,
            intArrayOf(Color.argb(100, 255, 233, 168), Color.argb(0, 255, 233, 168)),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r * 3.4f, p)
        p.shader = null
        p.color = Color.rgb(255, 233, 168)
        c.drawCircle(cx, cy, r, p)
    }

    private fun moon(c: Canvas, w: Float) {
        val cx = w * 0.16f
        val cy = 76f * d
        val r = 15f * d
        val a = Path()
        a.addCircle(cx, cy, r, Path.Direction.CW)
        val b = Path()
        b.addCircle(cx + r * 0.45f, cy - r * 0.2f, r * 0.85f, Path.Direction.CW)
        a.op(b, Path.Op.DIFFERENCE)
        p.color = Color.rgb(255, 243, 196)
        c.drawPath(a, p)
    }

    private fun stars(c: Canvas, w: Float, h: Float) {
        val rnd = Random(7)
        val top = (h - ground) * 0.62f
        val base = if (phase == 0) 235 else 140
        for (i in 0 until 28) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * top
            p.color = Color.WHITE
            p.alpha = (base * (0.35f + 0.65f * rnd.nextFloat())).toInt()
            c.drawCircle(x, y, d * (0.6f + rnd.nextFloat() * 0.9f), p)
        }
        p.alpha = 255
    }

    private fun dome(path: Path, cx: Float, baseY: Float, rx: Float, ry: Float) {
        path.addArc(RectF(cx - rx, baseY - ry, cx + rx, baseY + ry), 180f, 180f)
    }

    private fun mosque(c: Canvas, w: Float, h: Float) {
        val by = h - ground
        val sh = Math.min(82f * d, by * 0.5f)
        val cx = w * 0.5f
        val day = phase == 2 || phase == 3
        p.color = if (day) Color.argb(242, 16, 35, 56) else Color.argb(242, 6, 13, 31)
        val s = Path()
        s.addRect(0f, by, w, h, Path.Direction.CW)
        s.addRect(cx - 0.17f * w, by - 0.38f * sh, cx + 0.17f * w, by, Path.Direction.CW)
        dome(s, cx, by - 0.38f * sh, 0.12f * w, 0.42f * sh)
        for (sg in intArrayOf(-1, 1)) {
            val hx = cx + sg * 0.235f * w
            s.addRect(hx - 0.065f * w, by - 0.22f * sh, hx + 0.065f * w, by, Path.Direction.CW)
            dome(s, hx, by - 0.22f * sh, 0.055f * w, 0.17f * sh)
            val mx = cx + sg * 0.335f * w
            s.addRect(mx - 0.017f * w, by - 0.78f * sh, mx + 0.017f * w, by, Path.Direction.CW)
            s.addRect(mx - 0.03f * w, by - 0.62f * sh, mx + 0.03f * w, by - 0.58f * sh, Path.Direction.CW)
            dome(s, mx, by - 0.78f * sh, 0.026f * w, 0.1f * sh)
            s.addRect(mx - 0.6f * d, by - 0.98f * sh, mx + 0.6f * d, by - 0.88f * sh, Path.Direction.CW)
        }
        s.addRect(cx - 0.8f * d, by - 0.94f * sh, cx + 0.8f * d, by - 0.8f * sh, Path.Direction.CW)
        c.drawPath(s, p)
        crescent(c, cx, by - 0.94f * sh - 5f * d)
        if (!day) windows(c, w, cx, by, sh)
    }

    private fun crescent(c: Canvas, x: Float, y: Float) {
        val r = 4.5f * d
        val a = Path()
        a.addCircle(x, y, r, Path.Direction.CW)
        val b = Path()
        b.addCircle(x + r * 0.55f, y - r * 0.1f, r * 0.82f, Path.Direction.CW)
        a.op(b, Path.Op.DIFFERENCE)
        c.drawPath(a, p)
    }

    private fun windows(c: Canvas, w: Float, cx: Float, by: Float, sh: Float) {
        p.color = Color.argb(235, 255, 211, 107)
        val ww = 0.016f * w
        for (k in -2..2) {
            val x = cx + k * 0.055f * w
            c.drawRoundRect(RectF(x - ww / 2, by - 0.30f * sh, x + ww / 2, by - 0.08f * sh), ww / 2, ww / 2, p)
        }
        for (sg in intArrayOf(-1, 1)) {
            val mx = cx + sg * 0.335f * w
            c.drawRoundRect(RectF(mx - 0.005f * w, by - 0.5f * sh, mx + 0.005f * w, by - 0.38f * sh), 2f * d, 2f * d, p)
        }
    }

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radius)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
