package com.zikr.counter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CompanionChar(
    val id: String,
    val label: String,
    val category: String,
    val defaultName: String
)

object CompanionChars {
    val list = listOf(
        CompanionChar("dove", "الحمامة", "هادئة", "سلام"),
        CompanionChar("crescent", "الهلال", "رمضانية", "هلال"),
        CompanionChar("snow", "تلجة بالطاقية", "مرحة", "تلجة"),
        CompanionChar("star", "النجمة", "أطفال", "نجمة"),
        CompanionChar("lantern", "الفانوس", "رمضانية", "نور"),
        CompanionChar("bead", "حبة السبحة", "كلاسيكية", "سبحة"),
        CompanionChar("owl", "البومة", "هادئة", "حكمة"),
        CompanionChar("cat", "القطة", "مرحة", "لولو"),
        CompanionChar("cloud", "السحابة", "هادئة", "غيمة")
    )
    val categories = listOf("هادئة", "مرحة", "رمضانية", "كلاسيكية", "أطفال")
}

/**
 * Programmatically drawn 3D-feel cartoon companion: layered radial gradients,
 * soft shadow, glossy eyes and cheeks, transparent background, NO frame.
 * Animated (float / blink / signature motion / mood transitions) only while
 * attached and visible; respects the system animator-duration scale.
 */
class CompanionView(c: Context) : View(c) {

    var character: Int = 0
        set(v) { field = v.coerceIn(0, CompanionChars.list.size - 1); invalidate() }
    var mood: CompanionMood = CompanionMood.NORMAL
        set(v) {
            if (field != v) { field = v; popStart = System.currentTimeMillis() }
            invalidate()
        }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var popStart = 0L
    private val reduceMotion: Boolean = try {
        Settings.Global.getFloat(
            c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (e: Exception) { false }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            invalidate()
            handler.postDelayed(this, 50)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!reduceMotion && !running) { running = true; handler.post(tick) }
    }

    override fun onDetachedFromWindow() {
        running = false
        handler.removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            running = false; handler.removeCallbacks(tick)
        } else if (!reduceMotion && isAttachedToWindow && !running) {
            running = true; handler.post(tick)
        }
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private fun grad(cx: Float, cy: Float, r: Float, light: Int, mid: Int, dark: Int): RadialGradient =
        RadialGradient(cx, cy, r, intArrayOf(light, mid, dark), floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP)

    private fun col(hex: String): Int = Color.parseColor(hex)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val now = System.currentTimeMillis()
        val t = if (reduceMotion) 0.0 else now / 1000.0
        val speed = when (mood) {
            CompanionMood.CELEBRATE -> 2.6
            CompanionMood.SLEEPY -> 0.45
            CompanionMood.WORRIED -> 1.5
            else -> 1.0
        }
        val bob = (sin(t * 2.0 * speed) * h * 0.022).toFloat()
        val sway = (sin(t * 1.3 * speed) * 1.6).toFloat()
        // mood-change pop
        var scale = 1f
        val popAge = now - popStart
        if (!reduceMotion && popAge in 0..360) {
            val f = popAge / 360f
            scale = 1f + 0.10f * sin(f * PI).toFloat()
        }
        // soft ground shadow (shrinks as the character floats up)
        fill.shader = null
        fill.color = Color.argb(46, 0, 0, 0)
        val shW = w * (0.52f - bob / h * 0.35f)
        canvas.drawOval(RectF(w / 2 - shW / 2, h * 0.90f, w / 2 + shW / 2, h * 0.965f), fill)

        canvas.save()
        canvas.translate(w / 2, h / 2 + bob)
        canvas.rotate(sway)
        canvas.scale(scale, scale)
        canvas.translate(-w / 2, -h / 2)
        val u = minOf(w, h) / 100f // unit: character drawn in a 100x100 box
        canvas.translate((w - 100 * u) / 2, (h - 100 * u) / 2)
        canvas.scale(u, u)
        drawCharacter(canvas, t, speed)
        canvas.restore()
    }

    private fun blink(t: Double): Float {
        if (mood == CompanionMood.SLEEPY) return 0.08f
        if (reduceMotion) return 1f
        val cycle = (t % 4.4)
        return if (cycle > 4.22) 0.10f else 1f
    }

    /** Glossy cartoon face centred at (cx, cy); eye distance/size in units. */
    private fun face(canvas: Canvas, cx: Float, cy: Float, eyeDx: Float, eyeR: Float, t: Double, beak: Boolean = false) {
        val b = blink(t)
        // cheeks
        fill.shader = grad(cx - eyeDx - 4f, cy + 7f, 8f,
            Color.argb(150, 255, 150, 160), Color.argb(70, 255, 150, 160), Color.argb(0, 255, 150, 160))
        canvas.drawCircle(cx - eyeDx - 4f, cy + 7f, 8f, fill)
        fill.shader = grad(cx + eyeDx + 4f, cy + 7f, 8f,
            Color.argb(150, 255, 150, 160), Color.argb(70, 255, 150, 160), Color.argb(0, 255, 150, 160))
        canvas.drawCircle(cx + eyeDx + 4f, cy + 7f, 8f, fill)
        // brows
        stroke.color = col("#4A3628"); stroke.strokeWidth = 2.1f; stroke.strokeCap = Paint.Cap.ROUND
        val browY = cy - eyeR - 4.5f
        when (mood) {
            CompanionMood.WORRIED -> {
                canvas.drawLine(cx - eyeDx - 5f, browY - 2f, cx - eyeDx + 4f, browY + 2.5f, stroke)
                canvas.drawLine(cx + eyeDx + 5f, browY - 2f, cx + eyeDx - 4f, browY + 2.5f, stroke)
            }
            CompanionMood.THINKING -> {
                canvas.drawLine(cx - eyeDx - 5f, browY, cx - eyeDx + 5f, browY - 1f, stroke)
                canvas.drawLine(cx + eyeDx - 5f, browY - 3.5f, cx + eyeDx + 5f, browY - 3.5f, stroke)
            }
            else -> {
                canvas.drawArc(RectF(cx - eyeDx - 6f, browY - 3f, cx - eyeDx + 6f, browY + 5f), 200f, 140f, false, stroke)
                canvas.drawArc(RectF(cx + eyeDx - 6f, browY - 3f, cx + eyeDx + 6f, browY + 5f), 200f, 140f, false, stroke)
            }
        }
        // eyes
        for (s in intArrayOf(-1, 1)) {
            val ex = cx + s * eyeDx
            fill.shader = null; fill.color = col("#FFFFFF")
            canvas.drawOval(RectF(ex - eyeR, cy - eyeR * 1.12f * b, ex + eyeR, cy + eyeR * 1.12f * b), fill)
            fill.color = col("#1B2742")
            canvas.drawOval(RectF(ex - eyeR * 0.72f, cy - eyeR * 0.85f * b, ex + eyeR * 0.72f, cy + eyeR * 0.85f * b), fill)
            if (b > 0.5f) {
                fill.color = Color.WHITE
                canvas.drawCircle(ex + eyeR * 0.28f, cy - eyeR * 0.34f, eyeR * 0.30f, fill)
                canvas.drawCircle(ex - eyeR * 0.30f, cy + eyeR * 0.36f, eyeR * 0.16f, fill)
            }
        }
        // mouth / beak
        if (beak) {
            val open = if (mood == CompanionMood.HAPPY || mood == CompanionMood.CELEBRATE) 5.5f else 3.2f
            fill.shader = grad(cx - 2f, cy + 7f, 9f, col("#FFC46B"), col("#F5A623"), col("#D97E06"))
            val p = Path()
            p.moveTo(cx - 6.5f, cy + 7f)
            p.quadTo(cx, cy + 3.5f, cx + 6.5f, cy + 7f)
            p.quadTo(cx, cy + 7f + open + 4f, cx - 6.5f, cy + 7f)
            canvas.drawPath(p, fill)
            return
        }
        stroke.color = col("#7A3B2E"); stroke.strokeWidth = 2.4f
        when (mood) {
            CompanionMood.HAPPY, CompanionMood.CELEBRATE -> {
                fill.shader = null; fill.color = col("#8A3B2E")
                val p = Path()
                p.moveTo(cx - 7f, cy + 8f)
                p.quadTo(cx, cy + 19f, cx + 7f, cy + 8f)
                p.quadTo(cx, cy + 12.5f, cx - 7f, cy + 8f)
                canvas.drawPath(p, fill)
                fill.color = col("#FF8FA3")
                canvas.drawOval(RectF(cx - 3.6f, cy + 12.2f, cx + 3.6f, cy + 15.6f), fill)
            }
            CompanionMood.SLEEPY -> canvas.drawOval(RectF(cx - 2.6f, cy + 8f, cx + 2.6f, cy + 13.5f), stroke)
            CompanionMood.WORRIED -> canvas.drawArc(
                RectF(cx - 5.5f, cy + 11f, cx + 5.5f, cy + 19f), 200f, 140f, false, stroke)
            CompanionMood.THINKING -> canvas.drawLine(cx - 4f, cy + 11f, cx + 4.5f, cy + 9.5f, stroke)
            else -> canvas.drawArc(RectF(cx - 6f, cy + 5f, cx + 6f, cy + 16f), 25f, 130f, false, stroke)
        }
    }

    private fun sparkles(canvas: Canvas, t: Double, color: Int) {
        if (reduceMotion) return
        fill.shader = null
        val pts = arrayOf(16f to 22f, 84f to 18f, 90f to 52f, 10f to 58f)
        for ((i, pt) in pts.withIndex()) {
            val a = (0.35 + 0.65 * (0.5 + 0.5 * sin(t * 3.0 + i * 1.7))).toFloat()
            fill.color = Color.argb((a * 220).toInt(), Color.red(color), Color.green(color), Color.blue(color))
            val r = 2.6f * a + 0.8f
            val p = Path()
            p.moveTo(pt.first, pt.second - r * 1.8f)
            p.quadTo(pt.first, pt.second, pt.first + r * 1.8f, pt.second)
            p.quadTo(pt.first, pt.second, pt.first, pt.second + r * 1.8f)
            p.quadTo(pt.first, pt.second, pt.first - r * 1.8f, pt.second)
            p.quadTo(pt.first, pt.second, pt.first, pt.second - r * 1.8f)
            canvas.drawPath(p, fill)
        }
    }

    private fun drawCharacter(canvas: Canvas, t: Double, speed: Double) {
        when (CompanionChars.list[character].id) {
            "dove" -> drawDove(canvas, t, speed)
            "crescent" -> drawCrescent(canvas, t)
            "snow" -> drawSnow(canvas, t)
            "star" -> drawStar(canvas, t)
            "lantern" -> drawLantern(canvas, t)
            "bead" -> drawBead(canvas, t)
            "owl" -> drawOwl(canvas, t)
            "cat" -> drawCat(canvas, t)
            else -> drawCloud(canvas, t)
        }
        if (mood == CompanionMood.CELEBRATE || mood == CompanionMood.HAPPY)
            sparkles(canvas, t, col("#E6B94A"))
        if (mood == CompanionMood.SLEEPY && !reduceMotion) {
            fill.shader = null
            fill.color = col("#9DB8E8"); fill.textSize = 11f; fill.isFakeBoldText = true
            val rise = ((t * 6) % 16).toFloat()
            fill.alpha = (200 - rise * 10).toInt().coerceIn(0, 220)
            canvas.drawText("z", 76f, 26f - rise, fill)
            fill.textSize = 14f
            canvas.drawText("Z", 84f, 18f - rise * 0.8f, fill)
            fill.alpha = 255
        }
    }

    private fun drawDove(canvas: Canvas, t: Double, speed: Double) {
        val flap = if (reduceMotion) 0f else (sin(t * 5.2 * speed) * 9).toFloat()
        // tail
        fill.shader = grad(22f, 62f, 22f, col("#FFFFFF"), col("#E4ECF6"), col("#B9C9DE"))
        val tail = Path()
        tail.moveTo(34f, 66f); tail.quadTo(8f, 60f, 10f, 40f)
        tail.quadTo(26f, 46f, 36f, 56f); tail.close()
        canvas.drawPath(tail, fill)
        // far wing
        canvas.save(); canvas.rotate(flap, 66f, 58f)
        fill.shader = grad(80f, 40f, 30f, col("#FFFFFF"), col("#E9F0F9"), col("#B4C6DC"))
        val wing = Path()
        wing.moveTo(62f, 62f); wing.quadTo(92f, 52f, 90f, 22f)
        wing.quadTo(70f, 34f, 60f, 52f); wing.close()
        canvas.drawPath(wing, fill)
        canvas.restore()
        // body + head (one plump form)
        fill.shader = grad(38f, 34f, 58f, col("#FFFFFF"), col("#F2F6FC"), col("#C3D2E6"))
        canvas.drawOval(RectF(24f, 30f, 80f, 90f), fill)
        canvas.drawCircle(52f, 36f, 25f, fill)
        // crest
        fill.shader = grad(52f, 12f, 14f, col("#FFFFFF"), col("#E4ECF6"), col("#B9C9DE"))
        val crest = Path()
        crest.moveTo(42f, 16f); crest.quadTo(52f, 2f, 62f, 16f)
        crest.quadTo(52f, 11f, 42f, 16f); crest.close()
        canvas.drawPath(crest, fill)
        // near wing
        canvas.save(); canvas.rotate(-flap * 0.7f, 40f, 62f)
        fill.shader = grad(36f, 54f, 26f, col("#FFFFFF"), col("#E9F0F9"), col("#AFC4DC"))
        val wing2 = Path()
        wing2.moveTo(48f, 54f); wing2.quadTo(24f, 58f, 24f, 78f)
        wing2.quadTo(40f, 80f, 50f, 68f); wing2.close()
        canvas.drawPath(wing2, fill)
        canvas.restore()
        // green scarf + gold pendant
        fill.shader = grad(46f, 60f, 24f, col("#15936F"), col("#0E7A5F"), col("#095C46"))
        val scarf = Path()
        scarf.moveTo(32f, 60f); scarf.quadTo(52f, 70f, 72f, 60f)
        scarf.lineTo(70f, 70f); scarf.quadTo(52f, 79f, 34f, 70f); scarf.close()
        canvas.drawPath(scarf, fill)
        fill.shader = grad(50f, 74f, 7f, col("#FFE3A3"), col("#E6B94A"), col("#B8860B"))
        canvas.drawCircle(52f, 76f, 4.6f, fill)
        // feet
        stroke.color = col("#F5A623"); stroke.strokeWidth = 3f; stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(44f, 89f, 41f, 95f, stroke)
        canvas.drawLine(60f, 89f, 63f, 95f, stroke)
        face(canvas, 52f, 38f, 10.5f, 6.4f, t, beak = true)
    }

    private fun drawCrescent(canvas: Canvas, t: Double) {
        val glow = if (reduceMotion) 0.5f else (0.5 + 0.5 * sin(t * 2.2)).toFloat()
        fill.shader = grad(50f, 50f, 52f,
            Color.argb((60 + glow * 60).toInt(), 255, 214, 110),
            Color.argb(24, 255, 214, 110), Color.argb(0, 255, 214, 110))
        canvas.drawCircle(50f, 50f, 50f, fill)
        // crescent body: big circle minus offset circle (even-odd)
        val p = Path(); p.fillType = Path.FillType.EVEN_ODD
        p.addCircle(48f, 50f, 36f, Path.Direction.CW)
        p.addCircle(66f, 38f, 30f, Path.Direction.CW)
        fill.shader = grad(30f, 28f, 62f, col("#FFE9B0"), col("#F2C14E"), col("#C98F1B"))
        canvas.drawPath(p, fill)
        // little arms
        fill.shader = grad(20f, 62f, 12f, col("#FFE9B0"), col("#F2C14E"), col("#C98F1B"))
        canvas.drawOval(RectF(10f, 58f, 24f, 70f), fill)
        canvas.drawOval(RectF(58f, 66f, 72f, 78f), fill)
        // feet
        canvas.drawOval(RectF(30f, 84f, 44f, 92f), fill)
        canvas.drawOval(RectF(52f, 86f, 66f, 94f), fill)
        face(canvas, 40f, 50f, 9f, 5.8f, t)
        sparkles(canvas, t, col("#FFD66E"))
    }

    private fun drawSnow(canvas: Canvas, t: Double) {
        // arms
        fill.shader = grad(16f, 60f, 14f, col("#FFFFFF"), col("#EAF2FB"), col("#BFD2E8"))
        canvas.drawCircle(17f, 62f, 9f, fill)
        canvas.drawCircle(83f, 62f, 9f, fill)
        // body
        fill.shader = grad(36f, 32f, 60f, col("#FFFFFF"), col("#F4F9FF"), col("#C4D8EE"))
        canvas.drawCircle(50f, 56f, 36f, fill)
        // snow sparkle dots
        fill.shader = null; fill.color = Color.argb(140, 255, 255, 255)
        for ((x, y) in arrayOf(34f to 70f, 62f to 78f, 70f to 58f, 40f to 84f))
            canvas.drawCircle(x, y, 1.6f, fill)
        // prayer cap (taqiyah) with pattern band
        fill.shader = grad(40f, 16f, 34f, col("#1FA37E"), col("#0E7A5F"), col("#084C3A"))
        val cap = Path()
        cap.moveTo(24f, 36f)
        cap.quadTo(28f, 12f, 50f, 11f)
        cap.quadTo(72f, 12f, 76f, 36f)
        cap.quadTo(50f, 28f, 24f, 36f)
        cap.close()
        canvas.drawPath(cap, fill)
        stroke.color = col("#E6B94A"); stroke.strokeWidth = 1.8f
        for (i in 0..4) {
            val x = 32f + i * 9f
            canvas.drawLine(x, 27f, x + 4.5f, 21f, stroke)
            canvas.drawLine(x + 4.5f, 21f, x + 9f, 27f, stroke)
        }
        fill.shader = null; fill.color = col("#0A5F49")
        canvas.drawRoundRect(RectF(23f, 32f, 77f, 39f), 3.5f, 3.5f, fill)
        face(canvas, 50f, 56f, 11f, 6.6f, t)
    }

    private fun drawStar(canvas: Canvas, t: Double) {
        val glow = if (reduceMotion) 0.5f else (0.5 + 0.5 * sin(t * 2.6)).toFloat()
        fill.shader = grad(50f, 50f, 52f,
            Color.argb((55 + glow * 65).toInt(), 255, 220, 120),
            Color.argb(22, 255, 220, 120), Color.argb(0, 255, 220, 120))
        canvas.drawCircle(50f, 50f, 50f, fill)
        // rounded 5-point star
        val p = Path()
        val cx = 50f; val cy = 52f; val rO = 40f; val rI = 21f
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) rO else rI
            val a = -PI / 2 + i * PI / 5
            val x = cx + (r * cos(a)).toFloat(); val y = cy + (r * sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else {
                val pa = -PI / 2 + (i - 0.5) * PI / 5
                val mx = cx + (rI * 1.18f * cos(pa)).toFloat()
                val my = cy + (rI * 1.18f * sin(pa)).toFloat()
                p.quadTo(mx, my, x, y)
            }
        }
        p.close()
        fill.shader = grad(36f, 30f, 66f, col("#FFEFB8"), col("#F7C948"), col("#D99A16"))
        canvas.drawPath(p, fill)
        // arms
        canvas.drawOval(RectF(6f, 52f, 20f, 63f), fill)
        canvas.drawOval(RectF(80f, 52f, 94f, 63f), fill)
        face(canvas, 50f, 52f, 10f, 6.2f, t)
    }

    private fun drawLantern(canvas: Canvas, t: Double) {
        val flicker = if (reduceMotion) 0.7f else (0.7 + 0.3 * sin(t * 7.0) * sin(t * 3.1)).toFloat()
        fill.shader = grad(50f, 54f, 52f,
            Color.argb((70 * flicker + 30).toInt(), 255, 196, 90),
            Color.argb(26, 255, 196, 90), Color.argb(0, 255, 196, 90))
        canvas.drawCircle(50f, 54f, 50f, fill)
        // top dome + crescent finial
        fill.shader = grad(40f, 16f, 30f, col("#2E5FA3"), col("#1D4376"), col("#122C52"))
        val dome = Path()
        dome.moveTo(26f, 34f); dome.quadTo(30f, 14f, 50f, 13f)
        dome.quadTo(70f, 14f, 74f, 34f); dome.close()
        canvas.drawPath(dome, fill)
        stroke.color = col("#E6B94A"); stroke.strokeWidth = 2.6f; stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(RectF(43f, 0f, 57f, 14f), 110f, 300f, false, stroke)
        // gold bands
        fill.shader = grad(34f, 32f, 40f, col("#FFE3A3"), col("#E6B94A"), col("#A87B12"))
        canvas.drawRoundRect(RectF(24f, 32f, 76f, 39f), 3f, 3f, fill)
        canvas.drawRoundRect(RectF(27f, 80f, 73f, 88f), 3f, 3f, fill)
        // glass body with warm light
        fill.shader = grad(50f, 58f, 38f,
            col("#FFF3C4"), Color.argb(255, 255, (196 + 30 * flicker).toInt(), 92), col("#E08A1E"))
        canvas.drawRoundRect(RectF(28f, 39f, 72f, 80f), 16f, 16f, fill)
        // lattice sides
        stroke.color = col("#1D4376"); stroke.strokeWidth = 3.4f
        canvas.drawLine(31f, 41f, 31f, 78f, stroke)
        canvas.drawLine(69f, 41f, 69f, 78f, stroke)
        // arms + feet
        fill.shader = grad(18f, 60f, 12f, col("#FFE3A3"), col("#E6B94A"), col("#A87B12"))
        canvas.drawOval(RectF(12f, 56f, 26f, 67f), fill)
        canvas.drawOval(RectF(74f, 56f, 88f, 67f), fill)
        canvas.drawOval(RectF(36f, 88f, 48f, 94f), fill)
        canvas.drawOval(RectF(54f, 88f, 66f, 94f), fill)
        face(canvas, 50f, 58f, 9.5f, 6f, t)
    }

    private fun drawBead(canvas: Canvas, t: Double) {
        val swing = if (reduceMotion) 0f else (sin(t * 2.4) * 7).toFloat()
        // tassel swinging from the top
        canvas.save(); canvas.rotate(swing, 50f, 16f)
        stroke.color = col("#0E7A5F"); stroke.strokeWidth = 3f; stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(50f, 16f, 66f, 24f, stroke)
        fill.shader = grad(64f, 24f, 10f, col("#FFE3A3"), col("#E6B94A"), col("#A87B12"))
        canvas.drawCircle(67f, 26f, 5.5f, fill)
        stroke.color = col("#D9A62E"); stroke.strokeWidth = 2.2f
        for (i in -2..2) canvas.drawLine(67f + i * 2.4f, 30f, 67f + i * 3.4f, 48f, stroke)
        canvas.restore()
        // glossy emerald bead
        fill.shader = grad(34f, 34f, 58f, col("#5FE3B3"), col("#0FA36E"), col("#065F40"))
        canvas.drawCircle(50f, 56f, 34f, fill)
        // facet shine
        fill.shader = grad(36f, 38f, 16f,
            Color.argb(190, 255, 255, 255), Color.argb(60, 255, 255, 255), Color.argb(0, 255, 255, 255))
        canvas.drawOval(RectF(26f, 28f, 48f, 46f), fill)
        // gold cap + feet
        fill.shader = grad(44f, 18f, 14f, col("#FFE3A3"), col("#E6B94A"), col("#A87B12"))
        canvas.drawRoundRect(RectF(41f, 17f, 59f, 25f), 3.5f, 3.5f, fill)
        canvas.drawOval(RectF(34f, 88f, 46f, 94f), fill)
        canvas.drawOval(RectF(56f, 88f, 68f, 94f), fill)
        face(canvas, 50f, 56f, 11f, 6.6f, t)
    }

    private fun drawOwl(canvas: Canvas, t: Double) {
        // ear tufts
        fill.shader = grad(30f, 16f, 20f, col("#C98D54"), col("#A66A35"), col("#7A4A20"))
        val earL = Path(); earL.moveTo(24f, 30f); earL.lineTo(26f, 10f); earL.lineTo(40f, 22f); earL.close()
        canvas.drawPath(earL, fill)
        val earR = Path(); earR.moveTo(76f, 30f); earR.lineTo(74f, 10f); earR.lineTo(60f, 22f); earR.close()
        canvas.drawPath(earR, fill)
        // wings
        val flap = if (reduceMotion) 0f else (sin(t * 3.4) * 5).toFloat()
        canvas.save(); canvas.rotate(flap, 24f, 58f)
        fill.shader = grad(20f, 52f, 24f, col("#C98D54"), col("#A66A35"), col("#7A4A20"))
        canvas.drawOval(RectF(10f, 44f, 30f, 78f), fill)
        canvas.restore()
        canvas.save(); canvas.rotate(-flap, 76f, 58f)
        canvas.drawOval(RectF(70f, 44f, 90f, 78f), fill)
        canvas.restore()
        // body
        fill.shader = grad(38f, 30f, 60f, col("#DCA96B"), col("#B57A3E"), col("#7A4A20"))
        canvas.drawOval(RectF(20f, 18f, 80f, 92f), fill)
        // belly
        fill.shader = grad(50f, 66f, 30f, col("#FFF6E6"), col("#F3E2C2"), col("#D9BE8E"))
        canvas.drawOval(RectF(32f, 56f, 68f, 90f), fill)
        // face disc
        fill.shader = grad(50f, 42f, 30f, col("#FFF9EE"), col("#F7EAD2"), col("#E3CCA0"))
        canvas.drawOval(RectF(27f, 24f, 73f, 62f), fill)
        // gold glasses
        stroke.color = col("#C9962E"); stroke.strokeWidth = 2.6f
        canvas.drawCircle(39f, 42f, 12.5f, stroke)
        canvas.drawCircle(61f, 42f, 12.5f, stroke)
        canvas.drawLine(51.5f, 40f, 48.5f, 40f, stroke)
        // feet
        stroke.color = col("#F5A623"); stroke.strokeWidth = 3f; stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(42f, 91f, 39f, 96f, stroke)
        canvas.drawLine(58f, 91f, 61f, 96f, stroke)
        face(canvas, 50f, 42f, 11f, 6.2f, t, beak = true)
    }

    private fun drawCat(canvas: Canvas, t: Double) {
        val wag = if (reduceMotion) 0f else (sin(t * 3.0) * 10).toFloat()
        // tail
        canvas.save(); canvas.rotate(wag, 78f, 78f)
        stroke.color = col("#E8EEF6"); stroke.strokeWidth = 9f; stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(RectF(62f, 52f, 98f, 92f), -30f, 120f, false, stroke)
        canvas.restore()
        // ears
        fill.shader = grad(30f, 20f, 20f, col("#FFFFFF"), col("#EFF4FA"), col("#C9D6E8"))
        val earL = Path(); earL.moveTo(26f, 38f); earL.lineTo(28f, 14f); earL.lineTo(46f, 28f); earL.close()
        canvas.drawPath(earL, fill)
        val earR = Path(); earR.moveTo(74f, 38f); earR.lineTo(72f, 14f); earR.lineTo(54f, 28f); earR.close()
        canvas.drawPath(earR, fill)
        fill.shader = null; fill.color = col("#FFB3C2")
        val inL = Path(); inL.moveTo(31f, 33f); inL.lineTo(32.5f, 20f); inL.lineTo(42f, 28f); inL.close()
        canvas.drawPath(inL, fill)
        val inR = Path(); inR.moveTo(69f, 33f); inR.lineTo(67.5f, 20f); inR.lineTo(58f, 28f); inR.close()
        canvas.drawPath(inR, fill)
        // head/body
        fill.shader = grad(38f, 32f, 60f, col("#FFFFFF"), col("#F5F8FC"), col("#C9D6E8"))
        canvas.drawCircle(50f, 56f, 35f, fill)
        // little green cap
        fill.shader = grad(44f, 18f, 26f, col("#1FA37E"), col("#0E7A5F"), col("#084C3A"))
        canvas.drawArc(RectF(32f, 12f, 68f, 40f), 180f, 180f, true, fill)
        // tasbih necklace
        fill.shader = null
        for (i in 0..8) {
            val a = PI * (0.15 + 0.7 * i / 8.0)
            val x = 50f + (24f * cos(a)).toFloat()
            val y = 62f + (17f * sin(a)).toFloat()
            fill.color = col("#0FA36E")
            canvas.drawCircle(x, y, 2.6f, fill)
        }
        fill.color = col("#E6B94A")
        canvas.drawCircle(50f, 82f, 3.4f, fill)
        // whiskers
        stroke.color = Color.argb(120, 120, 135, 160); stroke.strokeWidth = 1.5f; stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(16f, 58f, 30f, 60f, stroke)
        canvas.drawLine(17f, 66f, 30f, 64f, stroke)
        canvas.drawLine(84f, 58f, 70f, 60f, stroke)
        canvas.drawLine(83f, 66f, 70f, 64f, stroke)
        face(canvas, 50f, 54f, 11f, 6.6f, t)
        // nose over mouth area
        fill.shader = null; fill.color = col("#FF8FA3")
        val nose = Path(); nose.moveTo(47f, 62f); nose.lineTo(53f, 62f); nose.lineTo(50f, 65.5f); nose.close()
        canvas.drawPath(nose, fill)
    }

    private fun drawCloud(canvas: Canvas, t: Double) {
        val drift = if (reduceMotion) 0f else (sin(t * 1.6) * 2.2).toFloat()
        canvas.save(); canvas.translate(drift, 0f)
        fill.shader = grad(38f, 34f, 58f, col("#FFFFFF"), col("#F2F7FF"), col("#BFD4EE"))
        canvas.drawCircle(36f, 58f, 20f, fill)
        canvas.drawCircle(54f, 44f, 24f, fill)
        canvas.drawCircle(70f, 58f, 18f, fill)
        canvas.drawRoundRect(RectF(22f, 52f, 84f, 80f), 14f, 14f, fill)
        // golden rain drop
        val dropY = if (reduceMotion) 84f else 82f + ((t * 9) % 10).toFloat()
        fill.shader = grad(74f, dropY - 4f, 9f, col("#FFE3A3"), col("#E6B94A"), col("#B8860B"))
        val drop = Path()
        drop.moveTo(76f, dropY - 8f)
        drop.quadTo(83f, dropY + 2f, 76f, dropY + 5f)
        drop.quadTo(69f, dropY + 2f, 76f, dropY - 8f)
        canvas.drawPath(drop, fill)
        face(canvas, 52f, 56f, 10.5f, 6.2f, t)
        canvas.restore()
    }
}
