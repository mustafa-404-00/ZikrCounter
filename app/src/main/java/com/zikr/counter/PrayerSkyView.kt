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
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

/**
 * Living theme: "Prayer Sky".
 *
 * The whole app background is a sky that follows the real prayer times:
 * the gradient continuously blends between night, dawn, morning, afternoon,
 * golden hour and dusk; the sun (or moon) travels an arc whose position is
 * the progress toward the next prayer; stars twinkle at night, clouds drift
 * by day, and a mosque silhouette with lit windows sits at the bottom.
 * Counting a dhikr sends a small burst of golden stars upward.
 */
class PrayerSkyView(private val a: MainActivity) : View(a) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density

    private data class Star(val x: Float, val y: Float, val r: Float, val ph: Float)
    private val stars = ArrayList<Star>()

    // burst: x, y, startMillis, seed
    private val bursts = ArrayList<FloatArray>()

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
        val rnd = Random(11)
        for (i in 0 until 120) {
            stars.add(
                Star(
                    rnd.nextFloat(), rnd.nextFloat() * 0.72f,
                    0.6f + rnd.nextFloat() * 1.5f, rnd.nextFloat() * 6.28f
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

    // Segment keyframes: night, dawn, morning, afternoon, golden, dusk
    private val tops = intArrayOf(
        Color.rgb(5, 9, 32), Color.rgb(27, 42, 94), Color.rgb(38, 116, 184),
        Color.rgb(52, 112, 172), Color.rgb(74, 62, 128), Color.rgb(38, 30, 88)
    )
    private val bots = intArrayOf(
        Color.rgb(22, 36, 82), Color.rgb(232, 138, 90), Color.rgb(126, 196, 232),
        Color.rgb(242, 177, 96), Color.rgb(238, 128, 64), Color.rgb(214, 96, 58)
    )
    private val darkness = floatArrayOf(1f, 0.55f, 0f, 0.05f, 0.25f, 0.75f)

    private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f).toInt(),
            (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f).toInt(),
            (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f).toInt()
        )
    }

    /** Returns segment index 0..5 and progress 0..1 toward the next prayer. */
    private fun segment(): Pair<Int, Float> {
        val now = System.currentTimeMillis()
        val t = AdhanCfg.times(a, 0)
        val tomorrowFajr = AdhanCfg.times(a, 1)[0]
        // boundaries: fajr, sunrise, dhuhr, asr, maghrib, isha
        val bounds = longArrayOf(t[0], t[1], t[2], t[3], t[4], t[5], tomorrowFajr)
        if (now < bounds[0]) {
            // before fajr: night segment started at yesterday's isha (approx. 11h before fajr)
            val start = bounds[0] - 11L * 3600000L
            return Pair(0, ((now - start).toFloat() / (bounds[0] - start)).coerceIn(0f, 1f))
        }
        for (i in 0 until 6) {
            if (now < bounds[i + 1]) {
                val seg = when (i) {
                    0 -> 1; 1 -> 2; 2 -> 3; 3 -> 4; 4 -> 5; else -> 0
                }
                val span = (bounds[i + 1] - bounds[i]).coerceAtLeast(1L)
                return Pair(seg, ((now - bounds[i]).toFloat() / span).coerceIn(0f, 1f))
            }
        }
        return Pair(0, 0.5f)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val (seg, prog) = segment()
        val next = (seg + 1) % 6
        // blend toward the next phase over the whole segment, easing at the ends
        val blend = prog * prog * (3f - 2f * prog)
        val top = lerpColor(tops[seg], tops[next], blend)
        val bot = lerpColor(bots[seg], bots[next], blend)
        val dark = darkness[seg] + (darkness[next] - darkness[seg]) * blend

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, top, bot, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null

        val nowMs = System.currentTimeMillis()
        if (dark > 0.03f) drawStars(c, w, h, dark, nowMs)
        if (dark < 0.85f) drawClouds(c, w, h, 1f - dark, nowMs)
        drawArcAndBody(c, w, h, seg, prog, dark)
        drawMosque(c, w, h, dark)
        drawBursts(c, nowMs)

        // gentle scrim so ivory text stays readable in every phase
        p.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.argb(72, 4, 8, 20), Color.argb(110, 4, 8, 20),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun drawStars(c: Canvas, w: Float, h: Float, dark: Float, nowMs: Long) {
        for (s in stars) {
            val tw = 0.55f + 0.45f * sin(nowMs / 650.0 + s.ph).toFloat()
            p.color = Color.WHITE
            p.alpha = (215f * dark * tw).toInt().coerceIn(0, 255)
            c.drawCircle(s.x * w, s.y * h, s.r * d, p)
        }
        p.alpha = 255
    }

    private fun drawClouds(c: Canvas, w: Float, h: Float, dayness: Float, nowMs: Long) {
        p.color = Color.WHITE
        val bases = floatArrayOf(0.12f, 0.55f, 0.82f, 0.34f)
        val ys = floatArrayOf(0.10f, 0.20f, 0.07f, 0.30f)
        for (i in bases.indices) {
            val speed = 0.004f + i * 0.0016f // fraction of width per second
            val drift = (nowMs / 1000f * speed) % 1.4f
            var x = (bases[i] + drift) % 1.4f - 0.2f
            x *= w
            val y = ys[i] * h
            val cw = w * (0.34f + i * 0.05f)
            p.alpha = (46f * dayness).toInt().coerceIn(0, 255)
            c.drawOval(RectF(x, y, x + cw, y + 34f * d), p)
            c.drawOval(RectF(x + cw * 0.22f, y - 16f * d, x + cw * 0.78f, y + 30f * d), p)
        }
        p.alpha = 255
    }

    private fun drawArcAndBody(c: Canvas, w: Float, h: Float, seg: Int, prog: Float, dark: Float) {
        val cx = w / 2f
        val cy = h * 0.60f
        val rx = w * 0.42f
        val ry = h * 0.34f
        val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 2f * d
        p.color = Color.argb(70, 255, 255, 255)
        c.drawArc(rect, 180f, 180f, false, p)
        p.strokeWidth = 3.5f * d
        p.color = Color.argb(210, 230, 185, 74)
        c.drawArc(rect, 180f, 180f * prog, false, p)
        p.style = Paint.Style.FILL

        val ang = Math.toRadians(180.0 + 180.0 * prog)
        val bx = cx + rx * cos(ang).toFloat()
        val by = cy + ry * sin(ang).toFloat()
        val r = 17f * d
        val isDay = seg == 2 || seg == 3 || seg == 4
        if (isDay) {
            p.shader = RadialGradient(
                bx, by, r * 3.6f,
                intArrayOf(Color.argb(120, 255, 224, 150), Color.argb(0, 255, 224, 150)),
                null, Shader.TileMode.CLAMP
            )
            c.drawCircle(bx, by, r * 3.6f, p)
            p.shader = null
            p.color = Color.rgb(255, 226, 150)
            c.drawCircle(bx, by, r, p)
        } else {
            // crescent thickness follows the Hijri day of the month
            val day = Hijri.today(a).substringBefore(' ').toIntOrNull() ?: 1
            val frac = 1f - Math.abs(day - 15) / 15f // 0 at month edges, 1 at full moon
            val cutOff = r * (0.18f + 0.62f * (1f - frac))
            val outer = Path(); outer.addCircle(bx, by, r, Path.Direction.CW)
            val cut = Path(); cut.addCircle(bx + cutOff, by - r * 0.22f, r * 0.86f, Path.Direction.CW)
            outer.op(cut, Path.Op.DIFFERENCE)
            p.shader = RadialGradient(
                bx, by, r * 3.2f,
                intArrayOf(Color.argb(70, 255, 243, 196), Color.argb(0, 255, 243, 196)),
                null, Shader.TileMode.CLAMP
            )
            c.drawCircle(bx, by, r * 3.2f, p)
            p.shader = null
            p.color = Color.rgb(255, 243, 196)
            c.drawPath(outer, p)
        }
    }

    private fun drawMosque(c: Canvas, w: Float, h: Float, dark: Float) {
        val ground = h * 0.945f
        val sil = Color.argb(235, 7, 12, 30)
        p.color = sil
        c.drawRect(0f, ground, w, h, p)
        val cx = w / 2f
        val domeR = w * 0.21f
        c.drawArc(RectF(cx - domeR, ground - domeR * 1.5f, cx + domeR, ground + domeR * 0.5f), 180f, 180f, true, p)
        c.drawRect(cx - domeR, ground - domeR * 0.5f, cx + domeR, ground, p)
        // finial crescent
        val fy = ground - domeR * 1.5f - 10f * d
        c.drawRect(cx - 1.5f * d, fy, cx + 1.5f * d, ground - domeR * 1.42f, p)
        val outer = Path(); outer.addCircle(cx, fy - 6f * d, 7f * d, Path.Direction.CW)
        val cut = Path(); cut.addCircle(cx + 3.5f * d, fy - 8f * d, 6f * d, Path.Direction.CW)
        outer.op(cut, Path.Op.DIFFERENCE)
        p.color = Color.rgb(230, 185, 74)
        c.drawPath(outer, p)
        p.color = sil
        for (sg in intArrayOf(-1, 1)) {
            val mx = cx + sg * w * 0.36f
            c.drawRect(mx - 7f * d, ground - 150f * d, mx + 7f * d, ground, p)
            c.drawRect(mx - 13f * d, ground - 118f * d, mx + 13f * d, ground - 108f * d, p)
            val spire = Path()
            spire.moveTo(mx - 13f * d, ground - 150f * d)
            spire.lineTo(mx + 13f * d, ground - 150f * d)
            spire.lineTo(mx, ground - 196f * d)
            spire.close()
            c.drawPath(spire, p)
        }
        // lit windows
        if (dark > 0.08f) {
            p.color = Color.rgb(255, 205, 110)
            p.alpha = (235f * dark).toInt().coerceIn(0, 255)
            for (i in -2..2) {
                val x = cx + i * w * 0.075f
                c.drawRoundRect(
                    RectF(x - 5f * d, ground - 34f * d, x + 5f * d, ground - 8f * d),
                    5f * d, 5f * d, p
                )
            }
            p.alpha = 255
        }
    }

    private fun drawBursts(c: Canvas, nowMs: Long) {
        if (bursts.isEmpty()) return
        val it = bursts.iterator()
        while (it.hasNext()) {
            val b = it.next()
            val age = nowMs - b[2].toLong()
            if (age > 950L) {
                it.remove()
                continue
            }
            val t = age / 950f
            for (i in 0 until 10) {
                val ang = b[3] + i * 0.628f
                val dist = (14f + 54f * t) * d
                val x = b[0] + cos(ang.toDouble()).toFloat() * dist
                val y = b[1] + sin(ang.toDouble()).toFloat() * dist * 0.7f - 66f * d * t
                p.color = Color.rgb(255, 214, 120)
                p.alpha = (235f * (1f - t)).toInt().coerceIn(0, 255)
                c.drawCircle(x, y, (3.2f - 1.8f * t) * d, p)
            }
        }
        p.alpha = 255
    }
}
