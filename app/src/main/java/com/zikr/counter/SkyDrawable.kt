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

object SkyPhase {
    // 0 night, 1 dawn, 2 day, 3 afternoon, 4 dusk
    fun now(a: MainActivity): Int {
        val now = System.currentTimeMillis()
        val t = AdhanCfg.times(a, 0)
        return when {
            now < t[0] -> 0
            now < t[1] -> 1
            now < t[3] -> 2
            now < t[4] -> 3
            now < t[5] -> 4
            else -> 0
        }
    }
}

// kind: 1 dunes, 2 lattice, 3 clouds
class SkyDrawable(
    private val phase: Int,
    private val kind: Int,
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
        val day = phase == 2 || phase == 3
        val clip = Path()
        clip.addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW)
        c.save()
        c.translate(bounds.left.toFloat(), bounds.top.toFloat())
        c.clipPath(clip)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, tops[phase], bots[phase], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = Color.argb(if (day) 70 else 40, 0, 0, 0)
        c.drawRect(0f, 0f, w, h, p)
        if (!day) stars(c, w, h)
        body(c, w, h, day)
        when (kind) {
            1 -> dunes(c, w, h, day)
            2 -> lattice(c, w, h)
            else -> clouds(c, w, h, day)
        }
        c.restore()
    }

    private fun stars(c: Canvas, w: Float, h: Float) {
        val rnd = Random(11)
        for (i in 0 until 22) {
            p.color = Color.WHITE
            p.alpha = (60 + 150 * rnd.nextFloat()).toInt()
            c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.7f, d * (0.6f + rnd.nextFloat()), p)
        }
        p.alpha = 255
    }

    private fun body(c: Canvas, w: Float, h: Float, day: Boolean) {
        val cx = w * 0.14f
        val cy = h * 0.3f
        val r = Math.min(h * 0.13f, 14f * d)
        if (day) {
            p.shader = RadialGradient(
                cx, cy, r * 3.4f,
                intArrayOf(Color.argb(100, 255, 233, 168), Color.argb(0, 255, 233, 168)),
                null, Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, r * 3.4f, p)
            p.shader = null
            p.color = Color.rgb(255, 233, 168)
            c.drawCircle(cx, cy, r, p)
        } else {
            val a = Path()
            a.addCircle(cx, cy, r, Path.Direction.CW)
            val b = Path()
            b.addCircle(cx + r * 0.45f, cy - r * 0.2f, r * 0.85f, Path.Direction.CW)
            a.op(b, Path.Op.DIFFERENCE)
            p.color = Color.rgb(255, 243, 196)
            c.drawPath(a, p)
        }
    }

    private fun dunes(c: Canvas, w: Float, h: Float, day: Boolean) {
        val a = Path()
        a.moveTo(0f, h * 0.78f)
        a.quadTo(w * 0.28f, h * 0.55f, w * 0.55f, h * 0.76f)
        a.quadTo(w * 0.8f, h * 0.92f, w, h * 0.7f)
        a.lineTo(w, h)
        a.lineTo(0f, h)
        a.close()
        p.color = if (day) Color.argb(170, 150, 98, 52) else Color.argb(190, 8, 16, 40)
        c.drawPath(a, p)
        val b = Path()
        b.moveTo(0f, h * 0.92f)
        b.quadTo(w * 0.35f, h * 0.74f, w * 0.7f, h * 0.9f)
        b.quadTo(w * 0.88f, h * 0.97f, w, h * 0.86f)
        b.lineTo(w, h)
        b.lineTo(0f, h)
        b.close()
        p.color = if (day) Color.argb(220, 116, 74, 38) else Color.argb(230, 4, 10, 28)
        c.drawPath(b, p)
    }

    private fun lattice(c: Canvas, w: Float, h: Float) {
        val s = 40f * d
        val r = s * 0.36f
        p.style = Paint.Style.STROKE
        p.strokeWidth = d
        p.color = Color.argb(34, 255, 255, 255)
        var y = s / 2
        while (y < h + s) {
            var x = s / 2
            while (x < w + s) {
                c.drawRect(x - r, y - r, x + r, y + r, p)
                c.save()
                c.rotate(45f, x, y)
                c.drawRect(x - r, y - r, x + r, y + r, p)
                c.restore()
                x += s
            }
            y += s
        }
        p.style = Paint.Style.FILL
    }

    private fun clouds(c: Canvas, w: Float, h: Float, day: Boolean) {
        p.color = Color.argb(if (day) 70 else 28, 255, 255, 255)
        c.drawOval(RectF(w * 0.48f, h * 0.18f, w * 0.86f, h * 0.34f), p)
        c.drawOval(RectF(w * 0.62f, h * 0.3f, w * 0.98f, h * 0.44f), p)
        c.drawOval(RectF(w * 0.3f, h * 0.62f, w * 0.66f, h * 0.76f), p)
    }

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radius)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
