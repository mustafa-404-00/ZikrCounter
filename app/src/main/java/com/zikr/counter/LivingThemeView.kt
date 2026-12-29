package com.zikr.counter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.view.Choreographer
import android.view.View
import java.util.Calendar
import java.util.Random
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Premium living themes. These are not pictures: every theme is a
 * layered, continuously simulated scene whose light follows the
 * prayer day, whose depth reacts to touch, and whose particles
 * answer every dhikr count.
 *
 *  1 Prayer Sky  — celestial arc, sun/moon, stars and cloud banks
 *  2 Mihrab      — fine geometric lattice, nested arches, lantern
 *  3 Garden      — flowing stems, veined leaves, petals and pollen
 *  4 Sea         — fluid wave layers, foam light and moon glitter
 */
class LivingThemeView(
    private val a: MainActivity,
    private val mode: Int,
    private val pal: Pal,
    private val preview: Boolean = false
) : View(a) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val d = resources.displayMetrics.density

    private data class Particle(
        val x: Float, val y: Float, val z: Float,
        val r: Float, val phase: Float, val speed: Float, val kind: Int
    )
    private val particles = ArrayList<Particle>()

    // x, y, startMs, seed
    private val bursts = ArrayList<FloatArray>()
    private val ripples = ArrayList<FloatArray>()

    private var touchX = 0.5f
    private var touchY = 0.38f
    private var parX = 0f
    private var parY = 0f
    private var touchGlow = 0f
    private var countPulse = 0f

    private val reducedMotion: Boolean = try {
        Settings.Global.getFloat(
            a.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (e: Exception) {
        false
    }

    private var running = false
    private var lastFrame = 0L
    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val minGap = if (preview) 66L else 16L
            val now = frameTimeNanos / 1000000L
            if (now - lastFrame >= minGap) {
                lastFrame = now
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val grain: Bitmap by lazy {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val rnd = Random(42)
        for (y in 0 until s) for (x in 0 until s) {
            val v = 118 + rnd.nextInt(90)
            bmp.setPixel(x, y, Color.argb(10, v, v, v))
        }
        bmp
    }

    init {
        val rnd = Random(101L + mode * 37L)
        val count = if (preview) 34 else 118
        for (i in 0 until count) {
            particles.add(
                Particle(
                    rnd.nextFloat(), rnd.nextFloat(),
                    0.25f + rnd.nextFloat() * 0.75f,
                    0.7f + rnd.nextFloat() * 2.4f,
                    rnd.nextFloat() * 6.283f,
                    0.35f + rnd.nextFloat() * 0.9f,
                    i % 4
                )
            )
        }
        isClickable = false
        isFocusable = false
    }

    fun burst(x: Float, y: Float) {
        if (reducedMotion) return
        bursts.add(
            floatArrayOf(
                x, y, System.currentTimeMillis().toFloat(),
                Math.random().toFloat() * 6.283f
            )
        )
        while (bursts.size > 18) bursts.removeAt(0)
        countPulse = 1f
        invalidate()
    }

    fun ripple(x: Float, y: Float) {
        touch(x, y, true)
    }

    fun touch(x: Float, y: Float, down: Boolean) {
        if (width > 0) touchX = (x / width).coerceIn(0f, 1f)
        if (height > 0) touchY = (y / height).coerceIn(0f, 1f)
        touchGlow = 1f
        if (down && !reducedMotion) {
            ripples.add(floatArrayOf(x, y, System.currentTimeMillis().toFloat(), 0f))
            while (ripples.size > 10) ripples.removeAt(0)
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!reducedMotion && !running) {
            running = true
            Choreographer.getInstance().postFrameCallback(frame)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frame)
        super.onDetachedFromWindow()
    }

    private fun alpha(col: Int, al: Int): Int =
        Color.argb(al.coerceIn(0, 255), Color.red(col), Color.green(col), Color.blue(col))

    private fun mix(c1: Int, c2: Int, f: Float): Int {
        val t = f.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt(),
            (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt(),
            (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        )
    }

    /** Smooth daylight curve, 0 deep night .. 1 midday. */
    private fun dayFactor(): Float {
        val cal = Calendar.getInstance()
        val h = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
        val v = sin((h - 6f) / 12f * Math.PI).toFloat()
        return (0.06f + 0.94f * max(0f, v)).coerceIn(0f, 1f)
    }

    /** Prayer segment and progress, used by the celestial arc. */
    private fun prayerProgress(): Pair<Int, Float> {
        return try {
            val now = System.currentTimeMillis()
            val t = AdhanCfg.times(a, 0)
            val bounds = longArrayOf(t[0], t[1], t[2], t[3], t[4], t[5], AdhanCfg.times(a, 1)[0])
            if (now < bounds[0]) {
                val start = bounds[0] - 11L * 3600000L
                Pair(0, ((now - start).toFloat() / (bounds[0] - start)).coerceIn(0f, 1f))
            } else {
                for (i in 0 until 6) {
                    if (now < bounds[i + 1]) {
                        val seg = when (i) { 0 -> 1; 1 -> 2; 2 -> 3; 3 -> 4; 4 -> 5; else -> 0 }
                        return Pair(
                            seg,
                            ((now - bounds[i]).toFloat() /
                                (bounds[i + 1] - bounds[i]).coerceAtLeast(1L)).coerceIn(0f, 1f)
                        )
                    }
                }
                Pair(0, 0.5f)
            }
        } catch (e: Exception) {
            Pair(0, 0.5f)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = System.currentTimeMillis() / 1000f
        val day = dayFactor()

        // Eased parallax: the scene leans gently toward the finger.
        val targetX = (touchX - 0.5f) * 18f * d
        val targetY = (touchY - 0.42f) * 12f * d
        parX += (targetX - parX) * 0.045f
        parY += (targetY - parY) * 0.045f
        touchGlow *= 0.965f
        countPulse *= 0.94f

        drawBase(canvas, w, h, t, day)
        when (mode) {
            1 -> drawSky(canvas, w, h, t, day)
            2 -> drawMihrab(canvas, w, h, t, day)
            3 -> drawGarden(canvas, w, h, t, day)
            else -> drawSea(canvas, w, h, t, day)
        }
        drawParticles(canvas, w, h, t, day)
        drawRipples(canvas)
        drawBursts(canvas)
        drawFinish(canvas, w, h, day)
    }

    private fun drawBase(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        val top = mix(mix(pal.bg, pal.accent, 0.20f + day * 0.10f), Color.BLACK, 0.18f)
        val mid = mix(pal.bg, pal.accent2, 0.10f + day * 0.05f)
        val bottom = mix(pal.bg, Color.BLACK, 0.48f)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, 0f, w * 0.25f, h,
            intArrayOf(top, mid, bottom), floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null

        // Aurora ribbons: wide soft strokes layered like silk.
        for (band in 0..3) {
            val baseY = h * (0.10f + band * 0.13f)
            val col = if (band % 2 == 0) pal.accent else pal.accent2
            for (pass in 0..2) {
                path.reset()
                val amp = h * (0.035f + band * 0.008f)
                var x = -w * 0.1f
                path.moveTo(x, baseY)
                while (x <= w * 1.1f) {
                    val y = baseY +
                        sin(x / w * 4.6f + t * (0.16f + band * 0.035f) + band * 1.4f) * amp +
                        sin(x / w * 10.5f - t * 0.11f) * amp * 0.28f +
                        parY * (0.25f + band * 0.12f)
                    path.lineTo(x + parX * (0.2f + band * 0.1f), y)
                    x += w / 36f
                }
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = (54f - pass * 15f) * d
                p.color = alpha(col, 13 + pass * 10 + (day * 8).toInt())
                canvas.drawPath(path, p)
            }
        }
        p.style = Paint.Style.FILL

        // Ambient light that follows touch and answers counting.
        val gx = touchX * w
        val gy = touchY * h
        val glowA = (34 + touchGlow * 74 + countPulse * 66).toInt()
        p.shader = RadialGradient(
            gx, gy, w * 0.62f,
            intArrayOf(alpha(pal.gold, glowA), alpha(pal.accent, glowA / 3), alpha(pal.gold, 0)),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun drawSky(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        val (seg, prog) = prayerProgress()
        val dark = 1f - day

        // Star field with depth and twinkle.
        if (dark > 0.12f) {
            for (s in particles) {
                if (s.y > 0.72f) continue
                val tw = 0.45f + 0.55f * sin(t * (0.8f + s.speed) + s.phase)
                val x = s.x * w + parX * s.z * 0.7f
                val y = s.y * h + parY * s.z * 0.5f
                p.color = alpha(Color.WHITE, (205 * dark * tw * s.z).toInt())
                canvas.drawCircle(x, y, s.r * 0.62f * d, p)
                if (s.z > 0.88f) {
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 0.8f * d
                    p.color = alpha(pal.gold, (105 * dark * tw).toInt())
                    val r = 5.5f * d
                    canvas.drawLine(x - r, y, x + r, y, p)
                    canvas.drawLine(x, y - r, x, y + r, p)
                    p.style = Paint.Style.FILL
                }
            }
        }

        // Layered cloud banks, lit from the sun/moon side.
        for (layer in 0..2) {
            val cy = h * (0.13f + layer * 0.11f)
            val drift = ((t * (0.006f + layer * 0.003f)) % 1.35f)
            for (i in 0..2) {
                val cx = ((i * 0.43f + drift + layer * 0.17f) % 1.35f - 0.18f) * w + parX * (0.3f + layer * 0.25f)
                val cw = w * (0.38f + layer * 0.07f)
                val ch = 30f * d + layer * 7f * d
                p.shader = RadialGradient(
                    cx, cy, cw * 0.55f,
                    intArrayOf(
                        alpha(mix(Color.WHITE, pal.gold, day * 0.35f), (42 + day * 48).toInt()),
                        alpha(Color.WHITE, 0)
                    ),
                    null, Shader.TileMode.CLAMP
                )
                rect.set(cx - cw / 2f, cy - ch, cx + cw / 2f, cy + ch)
                canvas.drawOval(rect, p)
                rect.set(cx - cw * 0.30f, cy - ch * 1.45f, cx + cw * 0.34f, cy + ch * 0.65f)
                canvas.drawOval(rect, p)
            }
        }
        p.shader = null

        // Prayer arc with progress and travelling sun / crescent.
        val cx = w / 2f + parX * 0.35f
        val cy = h * 0.62f + parY * 0.3f
        val rx = w * 0.43f
        val ry = h * 0.36f
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.4f * d
        p.color = alpha(Color.WHITE, 58)
        canvas.drawArc(rect, 180f, 180f, false, p)
        p.strokeWidth = 3.2f * d
        p.color = alpha(pal.gold, 225)
        canvas.drawArc(rect, 180f, 180f * prog, false, p)
        p.style = Paint.Style.FILL

        val ang = Math.toRadians(180.0 + 180.0 * prog)
        val bx = cx + rx * cos(ang).toFloat()
        val by = cy + ry * sin(ang).toFloat()
        val r = 17f * d
        val isDay = seg == 2 || seg == 3 || seg == 4
        p.shader = RadialGradient(
            bx, by, r * 4.2f,
            intArrayOf(alpha(pal.gold, 128), alpha(pal.gold, 0)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(bx, by, r * 4.2f, p)
        p.shader = null
        if (isDay) {
            p.color = mix(pal.gold, Color.WHITE, 0.45f)
            canvas.drawCircle(bx, by, r, p)
            p.color = alpha(Color.WHITE, 150)
            canvas.drawCircle(bx - r * 0.32f, by - r * 0.34f, r * 0.34f, p)
        } else {
            val outer = Path(); outer.addCircle(bx, by, r, Path.Direction.CW)
            val cut = Path(); cut.addCircle(bx + r * 0.48f, by - r * 0.24f, r * 0.84f, Path.Direction.CW)
            outer.op(cut, Path.Op.DIFFERENCE)
            p.color = mix(pal.gold, Color.WHITE, 0.55f)
            canvas.drawPath(outer, p)
        }

        drawMosqueSilhouette(canvas, w, h, dark)
    }

    private fun drawMosqueSilhouette(canvas: Canvas, w: Float, h: Float, dark: Float) {
        val ground = h * 0.955f
        val sil = alpha(mix(pal.bg, Color.BLACK, 0.72f), 238)
        p.color = sil
        canvas.drawRect(0f, ground, w, h, p)
        val cx = w / 2f + parX * 0.18f
        val domeR = w * 0.20f
        rect.set(cx - domeR, ground - domeR * 1.55f, cx + domeR, ground + domeR * 0.45f)
        canvas.drawArc(rect, 180f, 180f, true, p)
        canvas.drawRect(cx - domeR, ground - domeR * 0.52f, cx + domeR, ground, p)
        for (sg in intArrayOf(-1, 1)) {
            val mx = cx + sg * w * 0.36f
            canvas.drawRect(mx - 6.5f * d, ground - 148f * d, mx + 6.5f * d, ground, p)
            canvas.drawRect(mx - 13f * d, ground - 116f * d, mx + 13f * d, ground - 106f * d, p)
            path.reset()
            path.moveTo(mx - 13f * d, ground - 148f * d)
            path.lineTo(mx + 13f * d, ground - 148f * d)
            path.lineTo(mx, ground - 194f * d)
            path.close()
            canvas.drawPath(path, p)
        }
        if (dark > 0.08f) {
            p.color = alpha(mix(pal.gold, Color.WHITE, 0.25f), (235 * dark).toInt())
            for (i in -2..2) {
                val x = cx + i * w * 0.074f
                rect.set(x - 4.5f * d, ground - 34f * d, x + 4.5f * d, ground - 8f * d)
                canvas.drawRoundRect(rect, 5f * d, 5f * d, p)
            }
        }
    }

    private fun archPath(cx: Float, top: Float, bottom: Float, aw: Float): Path {
        val q = Path()
        q.moveTo(cx - aw / 2f, bottom)
        q.lineTo(cx - aw / 2f, top + aw * 0.46f)
        q.cubicTo(cx - aw / 2f, top + aw * 0.12f, cx - aw * 0.20f, top, cx, top)
        q.cubicTo(cx + aw * 0.20f, top, cx + aw / 2f, top + aw * 0.12f, cx + aw / 2f, top + aw * 0.46f)
        q.lineTo(cx + aw / 2f, bottom)
        q.close()
        return q
    }

    private fun drawMihrab(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        val cx = w / 2f + parX * 0.45f
        val top = h * 0.045f + parY * 0.3f
        val bottom = h * 1.02f
        val aw = w * 0.86f
        val breathe = 0.5f + 0.5f * sin(t * 0.42f)

        // Inner chamber glow.
        val chamber = archPath(cx, top, bottom, aw * 0.92f)
        p.shader = RadialGradient(
            cx, h * 0.34f, w * 0.72f,
            intArrayOf(
                alpha(mix(pal.gold, pal.accent, 0.35f), (92 + day * 46 + breathe * 34).toInt()),
                alpha(pal.bg, 18)
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(chamber, p)
        p.shader = null

        // Fine eight-point geometric lattice, clipped inside the arch.
        canvas.save()
        canvas.clipPath(chamber)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.75f * d
        val step = 34f * d
        var row = 0
        var yy = top - step
        while (yy < h + step) {
            var xx = cx - aw / 2f - step + if (row % 2 == 0) 0f else step / 2f
            while (xx < cx + aw / 2f + step) {
                val pulse = 0.5f + 0.5f * sin(t * 0.7f + (xx + yy) / (90f * d))
                p.color = alpha(pal.gold, (13 + pulse * 22).toInt())
                // rotated square + inner diamond = girih-like star tile
                path.reset()
                path.moveTo(xx, yy - step * 0.42f)
                path.lineTo(xx + step * 0.42f, yy)
                path.lineTo(xx, yy + step * 0.42f)
                path.lineTo(xx - step * 0.42f, yy)
                path.close()
                canvas.drawPath(path, p)
                rect.set(xx - step * 0.20f, yy - step * 0.20f, xx + step * 0.20f, yy + step * 0.20f)
                canvas.drawRect(rect, p)
                xx += step
            }
            yy += step * 0.86f
            row++
        }
        canvas.restore()
        p.style = Paint.Style.FILL

        // Nested arches with metallic gradient strokes.
        val scales = floatArrayOf(1f, 0.90f, 0.80f, 0.70f)
        for ((i, s) in scales.withIndex()) {
            val q = archPath(cx, top + (1f - s) * h * 0.085f, bottom, aw * s)
            p.style = Paint.Style.STROKE
            p.strokeWidth = (3.4f - i * 0.45f) * d
            p.shader = LinearGradient(
                cx - aw / 2f, top, cx + aw / 2f, h,
                intArrayOf(pal.accent2, pal.gold, pal.accent),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            p.alpha = 150 + i * 24
            canvas.drawPath(q, p)
            p.alpha = 255
            p.shader = null
        }
        p.style = Paint.Style.FILL

        // Hanging lantern: chain, faceted body, living flame glow.
        val sway = sin(t * 0.72f) * w * 0.014f + parX * 0.25f
        val lx = cx + sway
        val ly = top + h * 0.205f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f * d
        p.color = alpha(pal.gold, 190)
        canvas.drawLine(cx + sway * 0.35f, top + 4f * d, lx, ly - 30f * d, p)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            lx, ly, 86f * d,
            intArrayOf(alpha(pal.gold, (118 + breathe * 58).toInt()), alpha(pal.gold, 0)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(lx, ly, 86f * d, p)
        p.shader = null
        path.reset()
        path.moveTo(lx - 13f * d, ly - 30f * d)
        path.lineTo(lx + 13f * d, ly - 30f * d)
        path.lineTo(lx + 21f * d, ly - 8f * d)
        path.lineTo(lx + 15f * d, ly + 24f * d)
        path.lineTo(lx, ly + 36f * d)
        path.lineTo(lx - 15f * d, ly + 24f * d)
        path.lineTo(lx - 21f * d, ly - 8f * d)
        path.close()
        p.color = alpha(mix(pal.bg, Color.BLACK, 0.35f), 218)
        canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.6f * d
        p.color = pal.gold
        canvas.drawPath(path, p)
        canvas.drawLine(lx, ly - 30f * d, lx, ly + 36f * d, p)
        canvas.drawLine(lx - 21f * d, ly - 8f * d, lx + 21f * d, ly - 8f * d, p)
        p.style = Paint.Style.FILL
        val flame = 0.82f + 0.18f * sin(t * 7f) * sin(t * 3.1f)
        p.color = mix(pal.gold, Color.WHITE, 0.42f)
        rect.set(lx - 5.5f * d, ly - 10f * d * flame, lx + 5.5f * d, ly + 13f * d)
        canvas.drawOval(rect, p)
    }

    private fun drawGarden(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        // Sun/moon glow travelling with the day.
        val gx = w * (0.16f + day * 0.68f) + parX * 0.4f
        val gy = h * (0.34f - day * 0.20f) + parY * 0.3f
        p.shader = RadialGradient(
            gx, gy, w * 0.58f,
            intArrayOf(alpha(pal.gold, (62 + day * 96).toInt()), alpha(pal.gold, 0)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = alpha(mix(pal.gold, Color.WHITE, 0.38f), 210)
        canvas.drawCircle(gx, gy, 20f * d, p)

        // Distant layered hills.
        for (layer in 0..2) {
            val baseY = h * (0.78f + layer * 0.07f)
            path.reset()
            path.moveTo(-w * 0.05f, h)
            path.lineTo(-w * 0.05f, baseY)
            var x = -w * 0.05f
            while (x <= w * 1.05f) {
                val y = baseY +
                    sin(x / w * 5.4f + layer * 1.8f + t * 0.045f) * h * 0.020f +
                    sin(x / w * 11f - t * 0.03f) * h * 0.007f
                path.lineTo(x + parX * (0.15f + layer * 0.18f), y)
                x += w / 40f
            }
            path.lineTo(w * 1.05f, h)
            path.close()
            p.shader = LinearGradient(
                0f, baseY - h * 0.05f, 0f, h,
                alpha(mix(pal.accent, pal.bg, 0.28f + layer * 0.16f), 118 + layer * 42),
                alpha(mix(pal.bg, Color.BLACK, 0.42f), 235),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, p)
            p.shader = null
        }

        // Foreground stems with veined leaves, swaying in a breeze.
        for (i in 0..6) {
            val side = if (i % 2 == 0) -1f else 1f
            val bx = w * (0.06f + i * 0.145f) + parX * 0.55f
            val topY = h * (0.58f + (i % 3) * 0.09f)
            val sway = sin(t * 0.75f + i * 1.37f) * 13f * d + touchGlow * side * 5f * d
            path.reset()
            path.moveTo(bx, h * 1.02f)
            path.cubicTo(
                bx + side * 18f * d, h * 0.88f,
                bx - side * 12f * d + sway * 0.4f, h * 0.72f,
                bx + sway, topY
            )
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = 2.4f * d
            p.color = alpha(mix(pal.accent, Color.BLACK, 0.18f), 132)
            canvas.drawPath(path, p)
            p.style = Paint.Style.FILL
            for (leaf in 0..3) {
                val f = 0.24f + leaf * 0.20f
                val lx = bx + sway * f + side * (8f + leaf * 3f) * d
                val ly = h * 1.02f + (topY - h * 1.02f) * f
                drawLeaf(canvas, lx, ly, (17f + leaf * 3f) * d, side, t + i + leaf)
            }
        }

        // Drifting petals with soft shading.
        for ((idx, s) in particles.withIndex()) {
            if (idx % 2 != 0) continue
            val yy = ((s.y + t * 0.012f * s.speed) % 1f + 1f) % 1f
            val xx = s.x + sin(t * 0.55f * s.speed + s.phase) * 0.028f
            val x = xx * w + parX * s.z
            val y = yy * h + parY * s.z * 0.6f
            val size = (5f + s.r * 3.2f) * d * s.z
            val col = when (s.kind) {
                0 -> pal.accent; 1 -> pal.accent2; 2 -> pal.gold; else -> mix(pal.accent2, Color.WHITE, 0.35f)
            }
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate((t * 34f * s.speed + s.phase * 57f) % 360f)
            p.shader = LinearGradient(
                -size, 0f, size, 0f,
                alpha(mix(col, Color.WHITE, 0.42f), 158), alpha(col, 82),
                Shader.TileMode.CLAMP
            )
            path.reset()
            path.moveTo(-size, 0f)
            path.cubicTo(-size * 0.35f, -size * 0.72f, size * 0.55f, -size * 0.55f, size, 0f)
            path.cubicTo(size * 0.55f, size * 0.55f, -size * 0.35f, size * 0.72f, -size, 0f)
            canvas.drawPath(path, p)
            p.shader = null
            canvas.restore()
        }
    }

    private fun drawLeaf(canvas: Canvas, x: Float, y: Float, size: Float, side: Float, seed: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(side * (28f + sin(seed) * 9f))
        path.reset()
        path.moveTo(0f, 0f)
        path.cubicTo(size * 0.35f, -size * 0.62f, size * 0.95f, -size * 0.48f, size * 1.25f, 0f)
        path.cubicTo(size * 0.95f, size * 0.48f, size * 0.35f, size * 0.62f, 0f, 0f)
        p.shader = LinearGradient(
            0f, -size * 0.5f, size * 1.25f, size * 0.5f,
            alpha(mix(pal.accent, Color.WHITE, 0.20f), 205),
            alpha(mix(pal.accent, Color.BLACK, 0.30f), 215),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1f * d
        p.color = alpha(mix(pal.accent2, Color.WHITE, 0.25f), 150)
        canvas.drawLine(0f, 0f, size * 1.18f, 0f, p)
        p.style = Paint.Style.FILL
        canvas.restore()
    }

    private fun drawSea(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        val moonX = w * 0.72f + parX * 0.45f
        val moonY = h * 0.155f + parY * 0.3f
        p.shader = RadialGradient(
            moonX, moonY, w * 0.46f,
            intArrayOf(alpha(pal.gold, (58 + (1f - day) * 74).toInt()), alpha(pal.gold, 0)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        val outer = Path(); outer.addCircle(moonX, moonY, 24f * d, Path.Direction.CW)
        val cut = Path(); cut.addCircle(moonX + 11f * d, moonY - 7f * d, 21f * d, Path.Direction.CW)
        outer.op(cut, Path.Op.DIFFERENCE)
        p.color = mix(pal.gold, Color.WHITE, 0.48f)
        canvas.drawPath(outer, p)

        // Fluid layers; touch ripples physically lift nearby water.
        for (layer in 0..5) {
            val baseY = h * (0.47f + layer * 0.093f)
            val amp = h * (0.010f + layer * 0.0055f)
            path.reset()
            path.moveTo(-w * 0.04f, h)
            path.lineTo(-w * 0.04f, baseY)
            var x = -w * 0.04f
            while (x <= w * 1.04f) {
                var y = baseY +
                    sin(x / w * 8.6f + t * (0.62f + layer * 0.20f) + layer * 1.25f) * amp +
                    sin(x / w * 21f - t * 1.05f + layer) * amp * 0.34f
                for (r in ripples) {
                    val age = (System.currentTimeMillis() - r[2]) / 900f
                    if (age in 0f..1f) {
                        val dist = kotlin.math.abs(x - r[0]) / w
                        y -= sin(dist * 34f - age * 9f) * (1f - age) * 7f * d *
                            max(0f, 1f - dist * 2.4f)
                    }
                }
                path.lineTo(x + parX * (0.12f + layer * 0.10f), y)
                x += w / 44f
            }
            path.lineTo(w * 1.04f, h)
            path.close()
            val topCol = mix(pal.accent, pal.bg, 0.10f + layer * 0.12f)
            val botCol = mix(pal.bg, Color.BLACK, 0.22f + layer * 0.07f)
            p.shader = LinearGradient(
                0f, baseY - amp * 2f, 0f, h,
                alpha(topCol, 92 + layer * 27), alpha(botCol, 238),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, p)
            p.shader = null

            // Foam light riding each crest.
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = 1.15f * d
            p.color = alpha(mix(pal.accent2, Color.WHITE, 0.38f), 42 + layer * 18)
            var fx = 0f
            while (fx < w) {
                val fy = baseY +
                    sin(fx / w * 8.6f + t * (0.62f + layer * 0.20f) + layer * 1.25f) * amp +
                    sin(fx / w * 21f - t * 1.05f + layer) * amp * 0.34f
                if (sin(fx / w * 17f + t * 1.7f + layer * 2.1f) > 0.55f) {
                    canvas.drawLine(fx, fy, fx + (10f + layer * 3f) * d, fy - 1.5f * d, p)
                }
                fx += w / 30f
            }
            p.style = Paint.Style.FILL
        }

        // Moon glitter path.
        for (i in 0 until 34) {
            val yy = h * 0.50f + i * h * 0.0145f
            val spread = (7f + i * 1.75f) * d
            val off = sin(t * 2.1f + i * 1.63f) * spread * 0.52f
            val len = spread * (0.34f + 0.42f * (0.5f + 0.5f * sin(t * 3.2f + i * 2.17f)))
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = 2f * d
            p.color = alpha(pal.gold, (132 - i * 3).coerceAtLeast(16))
            canvas.drawLine(moonX + off - len / 2f, yy, moonX + off + len / 2f, yy, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun drawParticles(canvas: Canvas, w: Float, h: Float, t: Float, day: Float) {
        if (reducedMotion) return
        for (s in particles) {
            if (mode == 1 && s.y < 0.72f) continue
            if (mode == 3 && s.kind % 2 == 0) continue
            val rise = when (mode) { 2 -> 0.010f; 3 -> 0.006f; 4 -> 0.0035f; else -> 0.005f }
            val yy = ((s.y - t * rise * s.speed) % 1f + 1f) % 1f
            val xx = s.x + sin(t * 0.48f * s.speed + s.phase) * 0.014f * s.z
            val x = xx * w + parX * s.z
            val y = yy * h + parY * s.z * 0.65f
            val tw = 0.42f + 0.58f * (0.5f + 0.5f * sin(t * 1.7f * s.speed + s.phase))
            val col = if (s.kind == 0) pal.gold else pal.accent2
            val r = s.r * d * (0.55f + s.z * 0.75f)
            p.shader = RadialGradient(
                x, y, r * 3.4f,
                intArrayOf(alpha(col, (118 * tw * s.z).toInt()), alpha(col, 0)),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, r * 3.4f, p)
            p.shader = null
            p.color = alpha(mix(col, Color.WHITE, 0.35f), (190 * tw).toInt())
            canvas.drawCircle(x, y, r * 0.52f, p)
        }
    }

    private fun drawRipples(canvas: Canvas) {
        val now = System.currentTimeMillis().toFloat()
        val it = ripples.iterator()
        while (it.hasNext()) {
            val r = it.next()
            val age = (now - r[2]) / 950f
            if (age > 1f) { it.remove(); continue }
            val ease = 1f - (1f - age) * (1f - age)
            p.style = Paint.Style.STROKE
            for (k in 0..2) {
                val a2 = ease - k * 0.14f
                if (a2 < 0f) continue
                p.strokeWidth = (2.2f - k * 0.45f) * d
                p.color = alpha(
                    if (k == 0) pal.gold else pal.accent2,
                    (168 * (1f - age) * (1f - k * 0.24f)).toInt()
                )
                val rad = (9f + a2 * 76f) * d
                if (mode == 4) {
                    rect.set(r[0] - rad, r[1] - rad * 0.34f, r[0] + rad, r[1] + rad * 0.34f)
                    canvas.drawOval(rect, p)
                } else {
                    canvas.drawCircle(r[0], r[1], rad, p)
                }
            }
            p.style = Paint.Style.FILL
        }
    }

    private fun drawBursts(canvas: Canvas) {
        val now = System.currentTimeMillis().toFloat()
        val it = bursts.iterator()
        while (it.hasNext()) {
            val b = it.next()
            val age = (now - b[2]) / 1250f
            if (age > 1f) { it.remove(); continue }
            val ease = 1f - (1f - age) * (1f - age) * (1f - age)

            p.style = Paint.Style.STROKE
            p.strokeWidth = (3.6f * (1f - age) + 0.5f) * d
            p.color = alpha(pal.gold, (218 * (1f - age)).toInt())
            canvas.drawCircle(b[0], b[1], (13f + ease * 104f) * d, p)
            p.strokeWidth = 1.2f * d
            p.color = alpha(pal.accent2, (150 * (1f - age)).toInt())
            canvas.drawCircle(b[0], b[1], (7f + ease * 72f) * d, p)
            p.style = Paint.Style.FILL

            for (i in 0 until 22) {
                val ang = b[3] + i * 6.283f / 22f
                val speed = 0.72f + (i % 5) * 0.11f
                val dist = (9f + ease * 92f * speed) * d
                val x = b[0] + cos(ang) * dist
                val y = b[1] + sin(ang) * dist * 0.78f - age * age * 34f * d
                val col = when (i % 3) { 0 -> pal.gold; 1 -> pal.accent2; else -> pal.accent }
                val r = (3.4f * (1f - age) + 0.7f) * d
                p.shader = RadialGradient(
                    x, y, r * 3f,
                    intArrayOf(alpha(col, (205 * (1f - age)).toInt()), alpha(col, 0)),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawCircle(x, y, r * 3f, p)
                p.shader = null
                p.color = alpha(mix(col, Color.WHITE, 0.38f), (238 * (1f - age)).toInt())
                if (mode == 3) {
                    canvas.save(); canvas.translate(x, y); canvas.rotate(ang * 57f + age * 130f)
                    rect.set(-r * 1.5f, -r * 0.62f, r * 1.5f, r * 0.62f)
                    canvas.drawOval(rect, p); canvas.restore()
                } else {
                    canvas.drawCircle(x, y, r * 0.58f, p)
                }
            }
        }
    }

    private fun drawFinish(canvas: Canvas, w: Float, h: Float, day: Float) {
        // Fine film grain removes flat digital banding.
        p.alpha = 255
        var gy = 0f
        while (gy < h) {
            var gx = 0f
            while (gx < w) {
                canvas.drawBitmap(grain, gx, gy, p)
                gx += grain.width
            }
            gy += grain.height
        }

        // Vignette + readability scrim, stronger where cards stack.
        p.shader = RadialGradient(
            w / 2f, h * 0.42f, max(w, h) * 0.78f,
            intArrayOf(alpha(Color.BLACK, 0), alpha(Color.BLACK, 74)),
            floatArrayOf(0.58f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(alpha(pal.bg, 34), alpha(pal.bg, 62), alpha(pal.bg, 132)),
            floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        if (day < 0.22f) {
            p.color = alpha(Color.BLACK, 22)
            canvas.drawRect(0f, 0f, w, h, p)
        }
    }
}
