package com.zikr.counter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.util.Base64
import android.view.View
import java.util.Calendar
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real scene themes: full photographic scenes bundled in the app
 * (assets/themes/*.b64, compressed WebP) — Prayer Sky mosque at dawn,
 * a chocolate-and-copper mihrab, a garden of light, a sea of calm.
 * The scene drifts with a slow parallax, breathes with a soft glow,
 * is gently tinted (blended) by the chosen theme colour, reacts to
 * dhikr counting with a ring of light and to touch with a ripple,
 * and stays still under reduced-motion. A calm scrim keeps every
 * card and word readable on top; the adhan card and the orange
 * streak card are untouched. Scenes are bundled, no network.
 */
object SceneAssets {
    private val cache = HashMap<Int, Bitmap?>()
    private val names = mapOf(
        1 to "themes/sky.b64",
        2 to "themes/mihrab.b64",
        3 to "themes/garden.b64",
        4 to "themes/sea.b64"
    )

    fun bitmap(ctx: Context, mode: Int): Bitmap? {
        if (cache.containsKey(mode)) return cache[mode]
        val bmp = try {
            val path = names[mode] ?: return null
            val text = ctx.assets.open(path).bufferedReader().use { it.readText() }
            val bytes = Base64.decode(text.trim(), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            null
        }
        cache[mode] = bmp
        return bmp
    }
}

class SceneThemeView(
    private val a: MainActivity,
    private val mode: Int,
    private val pal: Pal
) : View(a) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val d = resources.displayMetrics.density
    private val bmp: Bitmap? = SceneAssets.bitmap(a, mode)

    private data class Mote(val x: Float, val y: Float, val r: Float, val ph: Float, val sp: Float)
    private val motes = ArrayList<Mote>()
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
        for (i in 0 until 42) {
            motes.add(
                Mote(
                    rnd.nextFloat(), rnd.nextFloat(),
                    0.7f + rnd.nextFloat() * 1.8f,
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

    /** 0 at deep night, 1 at midday — gently lifts scene brightness. */
    private fun dayFactor(): Float {
        val cal = Calendar.getInstance()
        val h = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
        return when {
            h < 5f -> 0.10f
            h < 7f -> 0.10f + (h - 5f) / 2f * 0.55f
            h < 16f -> 0.85f
            h < 19f -> 0.85f - (h - 16f) / 3f * 0.55f
            h < 21f -> 0.30f - (h - 19f) / 2f * 0.20f
            else -> 0.10f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = System.currentTimeMillis() / 1000f
        val day = dayFactor()
        val breathe = 0.5f + 0.5f * sin(t * 0.4f)

        val image = bmp
        if (image != null) {
            // Cover-fit with a slow parallax drift (a few dp, elegant).
            val scale = maxOf(w / image.width, h / image.height) * 1.06f
            val dw = image.width * scale
            val dh = image.height * scale
            val driftX = if (reducedMotion) 0f else sin(t * 0.07f) * 7f * d
            val driftY = if (reducedMotion) 0f else cos(t * 0.05f) * 9f * d
            val left = (w - dw) / 2f + driftX
            val top = (h - dh) / 2f + driftY
            canvas.drawBitmap(image, null, RectF(left, top, left + dw, top + dh), bmpPaint)
        } else {
            // Fallback only if an asset ever fails: deep theme gradient.
            p.shader = LinearGradient(
                0f, 0f, 0f, h, pal.preview, pal.bg, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, p)
            p.shader = null
        }

        // Blending: the chosen theme colour washes over the scene so
        // scene + surfaces + icons read as one identity.
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        p.color = alpha(pal.accent, 46)
        canvas.drawRect(0f, 0f, w, h, p)
        p.xfermode = null
        p.color = alpha(pal.bg, 34)
        canvas.drawRect(0f, 0f, w, h, p)

        // Breathing glow in the theme's gold.
        p.shader = RadialGradient(
            w * 0.5f, h * 0.30f, w * 0.78f,
            alpha(pal.gold, (26 + 30 * breathe + 22 * day).toInt()),
            alpha(pal.gold, 0), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null

        // Night deepens the scene a touch; day lifts it.
        if (day < 0.5f) {
            p.color = alpha(Color.BLACK, ((0.5f - day) * 64f).toInt())
            canvas.drawRect(0f, 0f, w, h, p)
        }

        // Dust motes / fireflies drifting up.
        if (!reducedMotion) {
            for (m in motes) {
                val yy = ((m.y - t * 0.007f * m.sp) % 1f + 1f) % 1f
                val xx = m.x + sin(t * 0.5f * m.sp + m.ph) * 0.012f
                val tw = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * 1.6f * m.sp + m.ph))
                p.color = alpha(pal.gold, (120 * tw).toInt())
                canvas.drawCircle(xx * w, yy * h, m.r * d, p)
            }
        }

        drawBursts(canvas)
        drawRipples(canvas)

        // Readability scrim: calmer at the bottom where cards stack.
        p.shader = LinearGradient(
            0f, 0f, 0f, h,
            alpha(pal.bg, 46), alpha(pal.bg, 118), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun drawBursts(canvas: Canvas) {
        val now = System.currentTimeMillis().toFloat()
        val it = bursts.iterator()
        while (it.hasNext()) {
            val b = it.next()
            val age = (now - b[2]) / 1100f
            if (age > 1f) {
                it.remove()
                continue
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = (3.5f * (1f - age) + 0.6f) * d
            p.color = alpha(pal.gold, (210 * (1f - age)).toInt())
            canvas.drawCircle(b[0], b[1], (14f + age * 92f) * d, p)
            p.style = Paint.Style.FILL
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

    private fun drawRipples(canvas: Canvas) {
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
