package com.zikr.counter

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.view.View
import java.util.Calendar
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

/**
 * Living themes beyond Prayer Sky, all tinted by the chosen palette:
 *  2 = المحراب الحي — a glowing mihrab arch, light rays breathing
 *      with the hour, dust motes rising; counting sends a ring of
 *      light out from the arch.
 *  3 = حديقة النور — soft petals and leaves drifting upward, denser
 *      and brighter by day, fireflies by night; counting blooms.
 *  4 = بحر السكينة — layered waves under a moon whose reflection
 *      shimmers; touching the water ripples, counting splashes light.
 * Every theme reacts to time of day, to dhikr counting (burst) and to
 * touch (ripple), and stays still under reduced-motion.
 */
class LivingThemeView(
    private val a: MainActivity,
    private val mode: Int,
    private val pal: Pal
) : View(a) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density

    private data class Mote(val x: Float, val y: Float, val r: Float, val ph: Float, val sp: Float)
    private val motes = ArrayList<Mote>()

    // burst / ripple: x, y, startMillis, seed
    private val bursts = ArrayList<FloatArray>()
    private val ripples = ArrayList<FloatArray>()

    private val reducedMotion: Boolean = try {
        Settings.Global.getFloat(
            a.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (e: Exception) {
        false
    }

    private var running = false
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            invalidate()
            postDelayed(this, 50L)
        }
    }

    init {
        val rnd = Random(7L + mode)
        for (i in 0 until 90) {
            motes.add(
                Mote(
                    rnd.nextFloat(), rnd.nextFloat(),
                    0.8f + rnd.nextFloat() * 2.2f,
                    rnd.nextFloat() * 6.28f, 0.4f + rnd.nextFloat()
                )
            )
        }
        isClickable = false
        isFocusable = false
    }

    fun burst(x: Float, y: Float) {
        if (reducedMotion) return
        bursts.add(floatArrayOf(x, y, System.currentTimeMillis().toFloat(), Math.random().toFloat() * 6.28f))
        while (bursts.size > 24) bursts.removeAt(0)
        invalidate()
    }

    fun ripple(x: Float, y: Float) {
        if (reducedMotion) return
        ripples.add(floatArrayOf(x, y, System.currentTimeMillis().toFloat(), 0f))
        while (ripples.size > 12) ripples.removeAt(0)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!reducedMotion && !running) {
            running = true
            post(tick)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    private fun alpha(col: Int, al: Int): Int =
        Color.argb(al.coerceIn(0, 255), Color.red(col), Color.green(col), Color.blue(col))

    private fun mix(col: Int, target: Int, f: Float): Int = Color.rgb(
        (Color.red(col) + (Color.red(target) - Color.red(col)) * f).toInt(),
        (Color.green(col) + (Color.green(target) - Color.green(col)) * f).toInt(),
        (Color.blue(col) + (Color.blue(target) - Color.blue(col)) * f).toInt()
    )

    /** 0 at deep night, 1 at midday — drives brightness of every scene. */
    private fun dayFactor(): Float {
        val cal = Calendar.getInstance()
        val h = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
        return when {
            h < 5f -> 0.08f
            h < 7f -> 0.08f + (h - 5f) / 2f * 0.55f
            h < 16f -> 0.85f
            h < 19f -> 0.85f - (h - 16f) / 3f * 0.55f
            h < 21f -> 0.30f - (h - 19f) / 2f * 0.22f
            else -> 0.08f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = System.currentTimeMillis() / 1000f
        val day = dayFactor()
        when (mode) {
            2 -> drawMihrab(canvas, w, h, t, day)
            3 -> drawGarden(canvas, w, h, t, day)
            else -> drawSea(canvas, w, h, t, day)
        }
        drawBursts(canvas, t)
        drawRipples(canvas, t)
        // readability scrim so cards/text always sit calmly on top
        p.shader = LinearGradient(
            0f, 0f, 0f, h,
            alpha(pal.bg, 70), alpha(pal.bg, 130), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun baseGradient(canvas: Canvas, w: Float, h: Float, day: Float, topMix: Float) {
        val top = mix(pal.bg, pal.accent, topMix + day * 0.10f)
        val bottom = mix(pal.bg, Color.BLACK, 0.35f)
        p.shader = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun drawMotes(canvas: Canvas, w: Float, h: Float, t: Float, col: Int, rise: Float) {
        for (m in motes) {
            val yy = ((m.y - t * 0.008f * m.sp * rise) % 1f + 1f) % 1f
            val xx = m.x + sin(t * 0.5f * m.sp + m.ph) * 0.012f
            val tw = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * 1.6f * m.sp + m.ph))
            p.color = alpha(col, (150 * tw).toInt())
            canvas.drawCircle(xx * w, yy * h, m.r * d, p)
        }
    }

    private fun drawMihrab(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        baseGradient(canvas, w, h, day, 0.10f)
        val cx = w / 2f
        val archW = w * 0.78f
        val archTop = h * 0.06f
        val archBottom = h * 0.98f
        val breathe = 0.5f + 0.5f * sin(t * 0.45f)

        // halo behind the arch
        p.shader = RadialGradient(
            cx, h * 0.38f, w * 0.72f,
            alpha(pal.gold, (60 + 70 * day + 30 * breathe).toInt()),
            alpha(pal.gold, 0), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null

        // light rays fanning from the arch crown
        p.style = Paint.Style.STROKE
        for (i in -5..5) {
            val ang = -Math.PI / 2 + i * 0.16 + sin(t * 0.3f + i) * 0.012
            val len = h * (0.55f + 0.10f * breathe)
            p.strokeWidth = (10 - Math.abs(i)) * d * 0.55f
            p.color = alpha(pal.gold, (16 + 26 * day).toInt())
            canvas.drawLine(
                cx, archTop + h * 0.10f,
                cx + (cos(ang) * len).toFloat(),
                archTop + h * 0.10f + (sin(ang) * len).toFloat(), p
            )
        }
        p.style = Paint.Style.FILL

        // nested arches: outer accent, middle gold, inner glow
        fun arch(scale: Float, col: Int, strokeDp: Float) {
            val aw = archW * scale
            val top = archTop + (1f - scale) * h * 0.10f
            val path = Path()
            path.moveTo(cx - aw / 2f, archBottom)
            path.lineTo(cx - aw / 2f, top + aw * 0.42f)
            path.cubicTo(
                cx - aw / 2f, top + aw * 0.10f,
                cx - aw * 0.18f, top,
                cx, top
            )
            path.cubicTo(
                cx + aw * 0.18f, top,
                cx + aw / 2f, top + aw * 0.10f,
                cx + aw / 2f, top + aw * 0.42f
            )
            path.lineTo(cx + aw / 2f, archBottom)
            p.style = Paint.Style.STROKE
            p.strokeWidth = strokeDp * d
            p.color = col
            canvas.drawPath(path, p)
            p.style = Paint.Style.FILL
        }
        arch(1.0f, alpha(pal.accent, 150), 3.5f)
        arch(0.88f, alpha(pal.gold, (170 + 60 * breathe).toInt()), 2.5f)
        arch(0.76f, alpha(pal.accent2, 110), 2f)

        // crescent lamp hanging in the arch, swaying gently
        val sway = sin(t * 0.8f) * w * 0.012f
        val lampY = archTop + h * 0.20f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.4f * d
        p.color = alpha(pal.gold, 180)
        canvas.drawLine(cx + sway * 0.4f, archTop + h * 0.02f, cx + sway, lampY, p)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx + sway, lampY + 16f * d, 52f * d,
            alpha(pal.gold, (120 + 80 * breathe).toInt()),
            alpha(pal.gold, 0), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx + sway, lampY + 16f * d, 52f * d, p)
        p.shader = null
        p.color = pal.gold
        canvas.drawCircle(cx + sway, lampY + 16f * d, 15f * d, p)
        p.color = mix(pal.bg, pal.accent, 0.10f)
        canvas.drawCircle(cx + sway + 7f * d, lampY + 11f * d, 13f * d, p)

        drawMotes(canvas, w, h, t, pal.gold, 1f)
    }

    private fun drawGarden(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        baseGradient(canvas, w, h, day, 0.16f)
        // soft sun/moon glow top corner, following the hour
        val gx = w * (0.18f + day * 0.64f)
        val gy = h * (0.30f - day * 0.18f)
        p.shader = RadialGradient(
            gx, gy, w * 0.55f,
            alpha(if (day > 0.4f) pal.gold else pal.accent2, (70 + 90 * day).toInt()),
            alpha(pal.gold, 0), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null

        // rolling hill silhouettes at the bottom
        for (layer in 0..2) {
            val baseY = h * (0.82f + layer * 0.06f)
            val path = Path()
            path.moveTo(0f, h)
            path.lineTo(0f, baseY)
            var x = 0f
            while (x <= w) {
                val y = baseY + sin(x / w * 6.28f + layer * 1.7f + t * 0.05f) * h * 0.018f
                path.lineTo(x, y)
                x += w / 24f
            }
            path.lineTo(w, h)
            path.close()
            p.color = alpha(mix(pal.accent, Color.BLACK, 0.25f + layer * 0.2f), 90 + layer * 45)
            canvas.drawPath(path, p)
        }

        // petals / leaves drifting and tumbling
        for ((idx, m) in motes.withIndex()) {
            val yy = ((m.y + t * 0.014f * m.sp) % 1f + 1f) % 1f
            val xx = m.x + sin(t * 0.7f * m.sp + m.ph) * 0.03f
            val col = when (idx % 3) {
                0 -> pal.accent
                1 -> pal.accent2
                else -> pal.gold
            }
            val tw = 0.5f + 0.5f * sin(t * 2f * m.sp + m.ph)
            p.color = alpha(col, (90 + 110 * tw).toInt())
            canvas.save()
            canvas.translate(xx * w, yy * h)
            canvas.rotate((t * 40f * m.sp + m.ph * 57f) % 360f)
            val s = (3.5f + m.r * 2.2f) * d
            canvas.drawOval(RectF(-s, -s * 0.45f, s, s * 0.45f), p)
            canvas.restore()
        }
        // fireflies at night
        if (day < 0.45f) drawMotes(canvas, w, h, t, pal.gold, 0.5f)
    }

    private fun drawSea(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        baseGradient(canvas, w, h, day, 0.08f)
        val moonX = w * 0.72f
        val moonY = h * 0.16f
        // moon + halo
        p.shader = RadialGradient(
            moonX, moonY, w * 0.42f,
            alpha(pal.gold, (60 + 60 * (1f - day)).toInt()),
            alpha(pal.gold, 0), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = mix(pal.gold, Color.WHITE, 0.35f)
        canvas.drawCircle(moonX, moonY, 24f * d, p)
        p.color = mix(pal.bg, pal.accent, 0.08f)
        canvas.drawCircle(moonX + 11f * d, moonY - 7f * d, 21f * d, p)
        if (day < 0.5f) drawMotes(canvas, w, h * 0.5f, t, Color.WHITE, 0.25f)

        // layered waves
        for (layer in 0..4) {
            val baseY = h * (0.52f + layer * 0.105f)
            val amp = h * (0.012f + layer * 0.006f)
            val path = Path()
            path.moveTo(0f, h)
            path.lineTo(0f, baseY)
            var x = 0f
            while (x <= w) {
                val y = baseY +
                    sin(x / w * 9.4f + t * (0.7f + layer * 0.22f) + layer * 1.3f) * amp +
                    sin(x / w * 23f - t * 1.1f) * amp * 0.35f
                path.lineTo(x, y)
                x += w / 32f
            }
            path.lineTo(w, h)
            path.close()
            val col = mix(pal.accent, pal.bg, 0.15f + layer * 0.13f)
            p.color = alpha(col, 70 + layer * 34)
            canvas.drawPath(path, p)
        }
        // moon reflection: shimmering dashes under the moon
        for (i in 0 until 26) {
            val yy = h * 0.54f + i * h * 0.017f
            val spread = (i * 1.6f + 8f) * d
            val off = sin(t * 2.2f + i * 1.7f) * spread * 0.55f
            val len = spread * (0.5f + 0.5f * sin(t * 3f + i * 2.3f))
            p.color = alpha(pal.gold, (120 - i * 4).coerceAtLeast(18))
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2.2f * d
            p.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(moonX + off - len / 2f, yy, moonX + off + len / 2f, yy, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun drawBursts(canvas: Canvas, t: Float) {
        val now = System.currentTimeMillis().toFloat()
        val it = bursts.iterator()
        while (it.hasNext()) {
            val b = it.next()
            val age = (now - b[2]) / 1100f
            if (age > 1f) {
                it.remove()
                continue
            }
            // expanding ring
            p.style = Paint.Style.STROKE
            p.strokeWidth = (3.5f * (1f - age) + 0.6f) * d
            p.color = alpha(pal.gold, (210 * (1f - age)).toInt())
            canvas.drawCircle(b[0], b[1], (14f + age * 92f) * d, p)
            p.style = Paint.Style.FILL
            // sparks
            for (i in 0 until 14) {
                val ang = b[3] + i * 6.283f / 14f
                val dist = (10f + age * 78f) * d
                val sx = b[0] + cos(ang) * dist
                val sy = b[1] + sin(ang) * dist - age * age * 26f * d
                p.color = alpha(if (i % 2 == 0) pal.gold else pal.accent2, (235 * (1f - age)).toInt())
                canvas.drawCircle(sx, sy, (3.2f * (1f - age) + 0.8f) * d, p)
            }
        }
    }

    private fun drawRipples(canvas: Canvas, t: Float) {
        val now = System.currentTimeMillis().toFloat()
        val it = ripples.iterator()
        while (it.hasNext()) {
            val r = it.next()
            val age = (now - r[2]) / 900f
            if (age > 1f) {
                it.remove()
                continue
            }
            p.style = Paint.Style.STROKE
            for (k in 0..2) {
                val a2 = age - k * 0.16f
                if (a2 < 0f) continue
                p.strokeWidth = 2f * d
                p.color = alpha(pal.accent2, (150 * (1f - a2)).toInt())
                canvas.drawCircle(r[0], r[1], (8f + a2 * 64f) * d, p)
            }
            p.style = Paint.Style.FILL
        }
    }
}
