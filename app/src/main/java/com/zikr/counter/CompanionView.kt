package com.zikr.counter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class CompanionChar(
    val id: String,
    val label: String,
    val category: String,
    val defaultName: String,
    val asset: String
)

object CompanionChars {
    val list = listOf(
        CompanionChar("dove", "الحمامة", "هادئة", "سلام", "companion_dove.b64"),
        CompanionChar("crescent", "الهلال", "رمضانية", "هلال", "companion_crescent.b64"),
        CompanionChar("snow", "تلجة بالطاقية", "مرحة", "تلجة", "companion_snowball.b64"),
        CompanionChar("star", "النجمة", "أطفال", "نجمة", "companion_star.b64"),
        CompanionChar("lantern", "الفانوس", "رمضانية", "نور", "companion_lantern.b64"),
        CompanionChar("bead", "حبة السبحة", "كلاسيكية", "سبحة", "companion_bead.b64"),
        CompanionChar("owl", "البومة", "هادئة", "حكمة", "companion_owl.b64"),
        CompanionChar("cat", "القطة", "مرحة", "لولو", "companion_cat.b64"),
        CompanionChar("cloud", "السحابة", "هادئة", "غيمة", "companion_cloud.b64"),
        CompanionChar("camel", "الجمل", "كلاسيكية", "سفينة", "companion_camel.b64"),
        CompanionChar("palm", "النخلة", "كلاسيكية", "نخلة", "companion_palm.b64"),
        CompanionChar("book", "الكتاب", "كلاسيكية", "كتاب", "companion_book.b64"),
        CompanionChar("dome", "القبة", "رمضانية", "قبة", "companion_dome.b64"),
        CompanionChar("date", "التمرة", "أطفال", "تمرة", "companion_date.b64"),
        CompanionChar("talga", "تلجة الأصلية", "مرحة", "تلجة", "companion_talga.b64"),
        CompanionChar("bird", "العصفور", "مرحة", "زقزوق", "companion_bird.b64"),
        CompanionChar("rabbit", "الأرنب", "مرحة", "قطن", "companion_rabbit.b64"),
        CompanionChar("turtle", "السلحفاة", "هادئة", "صبر", "companion_turtle.b64"),
        CompanionChar("fox", "الثعلب", "مرحة", "فلفل", "companion_fox.b64"),
        CompanionChar("penguin", "البطريق", "أطفال", "ثلج", "companion_penguin.b64"),
        CompanionChar("bee", "النحلة", "أطفال", "عسل", "companion_bee.b64"),
        CompanionChar("sun", "الشمس", "أطفال", "شمس", "companion_sun.b64"),
        CompanionChar("moon", "القمر النعسان", "هادئة", "قمر", "companion_moon.b64")
    )
    val categories = listOf("هادئة", "مرحة", "رمضانية", "كلاسيكية", "أطفال")
}

/**
 * The companion as the exact 3D character artwork the user approved (cut out
 * with a transparent background, NO frame). Motion is deliberately CALM
 * and organised (user verdict 2026-12-29: the old always-on float/tilt/
 * sway read as constant shaking up and down): at rest there is only a
 * very slow, tiny breathing drift; while it speaks ([still]) the pose is
 * completely frozen so the speech cloud and its text never jitter; lively
 * movement (dance, somersault) is a rare scheduled moment driven by
 * CompanionOverlay, never a permanent ambient loop. Animation runs only
 * while attached and visible, and respects the animator-duration scale.
 *
 * Honest limit: this is animated 3D artwork via transforms, not a live 3D
 * model — but the shapes are exactly the approved samples.
 */
class CompanionView(c: Context) : View(c) {

    var character: Int = 0
        set(v) {
            val nv = v.coerceIn(0, CompanionChars.list.size - 1)
            if (field != nv) { field = nv; bitmap = null; popStart = now() }
            invalidate()
        }

    /** True while the speech cloud is showing: pose frozen, no drift,
     *  no sway, no sparkles — the companion stands still and talks. */
    var still: Boolean = false
        set(v) { if (field != v) { field = v; invalidate() } }

    var mood: CompanionMood = CompanionMood.NORMAL
        set(v) {
            if (field != v) { prevMood = field; field = v; moodStart = now() }
            invalidate()
        }

    private var prevMood = CompanionMood.NORMAL
    private var moodStart = 0L
    private var popStart = 0L
    private var bitmap: Bitmap? = null
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private val born = System.currentTimeMillis()
    private val reduceMotion: Boolean = try {
        Settings.Global.getFloat(
            c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (e: Exception) { false }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 0, 0, 0) }
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6B94A") }
    private val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8FB4E8"); textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }

    private fun now() = System.currentTimeMillis()

    // Character artwork ships as base64 text assets (exact approved samples,
    // transparent background) and is decoded once per character.
    private fun loadBitmap(): Bitmap? = try {
        val text = context.assets.open(
            "companion/" + CompanionChars.list[character].asset
        ).bufferedReader().readText()
        val bytes = android.util.Base64.decode(text, android.util.Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: Exception) { null }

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
        if (visibility == VISIBLE && isAttachedToWindow && !reduceMotion && !running) {
            running = true; handler.post(tick)
        } else if (visibility != VISIBLE) {
            running = false; handler.removeCallbacks(tick)
        }
    }

    /** Motion profile per character: breathing amplitude (fraction of
     *  height — a few px at most), tilt degrees, speed. All values are
     *  roughly a third of the old float so rest reads as stillness. */
    private fun profile(): Triple<Float, Float, Float> = when (CompanionChars.list[character].id) {
        "dove", "owl" -> Triple(0.014f, 1.0f, 0.65f)
        "cloud" -> Triple(0.018f, 0.6f, 0.45f)
        "crescent", "star", "lantern" -> Triple(0.015f, 1.2f, 0.55f)
        "snow", "talga", "cat", "date" -> Triple(0.011f, 1.1f, 0.7f)
        "bird", "bee" -> Triple(0.017f, 1.3f, 0.8f)
        "rabbit", "fox" -> Triple(0.014f, 1.2f, 0.75f)
        "turtle", "moon" -> Triple(0.008f, 0.7f, 0.4f)
        "penguin" -> Triple(0.010f, 1.4f, 0.65f)
        "sun" -> Triple(0.015f, 1.0f, 0.55f)
        "bead", "dome", "book" -> Triple(0.009f, 0.8f, 0.5f)
        else -> Triple(0.010f, 0.9f, 0.55f)
    }

    private data class Pose(
        val dy: Float, val tilt: Float, val sx: Float, val sy: Float,
        val alpha: Int, val sparkle: Float, val droop: Float, val dx: Float = 0f
    )

    private fun poseFor(m: CompanionMood, t: Float, amp: Float, tiltAmp: Float, speed: Float): Pose {
        // Speaking: completely frozen. The cloud, its dots and the text
        // must be rock-steady while the user reads.
        if (still) return Pose(0f, 0f, 1f, 1f, 255, 0f,
            if (m == CompanionMood.SLEEPY) 1f else 0f)
        val w = t * speed
        return when (m) {
            CompanionMood.NORMAL -> Pose(
                dy = sin(w * 1.1f) * amp,
                tilt = sin(w * 0.7f) * tiltAmp,
                sx = 1f + sin(w * 1.1f + 1.2f) * 0.006f,
                sy = 1f - sin(w * 1.1f + 1.2f) * 0.006f,
                alpha = 255, sparkle = 0f, droop = 0f
            )
            CompanionMood.HAPPY -> Pose(
                dy = sin(w * 1.7f) * amp * 1.3f,
                tilt = sin(w * 1.1f) * tiltAmp * 1.3f,
                sx = 1f + sin(w * 1.7f) * 0.01f,
                sy = 1f - sin(w * 1.7f) * 0.01f,
                alpha = 255, sparkle = 0.35f, droop = 0f
            )
            CompanionMood.CELEBRATE -> {
                val hop = abs(sin(w * 2.4f))
                Pose(
                    dy = -hop * amp * 2.4f,
                    tilt = sin(w * 2.4f) * tiltAmp * 1.6f,
                    sx = 1f + (1f - hop) * 0.03f,
                    sy = 1f - (1f - hop) * 0.03f + hop * 0.02f,
                    alpha = 255, sparkle = 0.8f, droop = 0f
                )
            }
            CompanionMood.WORRIED -> Pose(
                dy = sin(w * 1.2f) * amp * 0.5f,
                tilt = sin(w * 1.2f) * 1.2f,
                sx = 0.992f, sy = 1.008f,
                alpha = 255, sparkle = 0f, droop = 0.25f
            )
            CompanionMood.SLEEPY -> Pose(
                dy = 0.02f + sin(w * 0.7f) * amp * 0.5f,
                tilt = 4f + sin(w * 0.7f) * 0.8f,
                sx = 1.01f, sy = 0.98f,
                alpha = 255, sparkle = 0f, droop = 1f
            )
            CompanionMood.THINKING -> Pose(
                dy = sin(w * 0.9f) * amp * 0.6f,
                tilt = -4f + sin(w * 0.6f) * 1f,
                sx = 1f, sy = 1f,
                alpha = 255, sparkle = 0f, droop = 0.15f
            )
        }
    }

    private fun blend(a: Pose, b: Pose, f: Float): Pose = Pose(
        a.dy + (b.dy - a.dy) * f, a.tilt + (b.tilt - a.tilt) * f,
        a.sx + (b.sx - a.sx) * f, a.sy + (b.sy - a.sy) * f,
        (a.alpha + (b.alpha - a.alpha) * f).toInt(),
        a.sparkle + (b.sparkle - a.sparkle) * f,
        a.droop + (b.droop - a.droop) * f
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = bitmap ?: loadBitmap()?.also { bitmap = it } ?: return

        val w = width.toFloat(); val h = height.toFloat()
        val t = if (reduceMotion) 0.6f else (now() - born) / 1000f
        val (amp, tiltAmp, speed) = profile()

        // smooth mood transition (650ms ease)
        val mf = if (reduceMotion) 1f else
            ((now() - moodStart) / 650f).coerceIn(0f, 1f)
        val ease = mf * mf * (3 - 2 * mf)
        val pose = blend(
            poseFor(prevMood, t, amp, tiltAmp, speed),
            poseFor(mood, t, amp, tiltAmp, speed), ease
        )

        // entrance / character-change: one smooth ease-in, no overshoot
        val pf = if (reduceMotion) 1f else ((now() - popStart) / 300f).coerceIn(0f, 1f)
        val pop = 0.85f + 0.15f * (1f - (1f - pf) * (1f - pf))

        val pad = w * 0.09f
        val boxW = w - pad * 2; val boxH = h - pad * 2
        val scale = minOf(boxW / bmp.width, boxH / bmp.height)
        val dw = bmp.width * scale; val dh = bmp.height * scale
        val sway = if (reduceMotion || still) 0f else sin(t * speed * 0.9f) * w * 0.008f
        val cx = w / 2f + sway
        val baseY = h / 2f + pose.dy * h
        val left = cx - dw / 2f; val top = baseY - dh / 2f

        // soft ground shadow reacting to float height
        val lift = (-pose.dy).coerceIn(-0.05f, 0.14f)
        val shW = dw * (0.52f - lift * 0.9f)
        shadowPaint.alpha = (80 - lift * 260).toInt().coerceIn(28, 90)
        canvas.drawOval(
            RectF(cx - shW / 2, h - pad * 0.9f, cx + shW / 2, h - pad * 0.15f), shadowPaint
        )

        canvas.save()
        canvas.translate(cx, baseY + dh * 0.32f)
        canvas.rotate(pose.tilt)
        canvas.scale(pose.sx * pop, pose.sy * pop)
        canvas.translate(-cx, -(baseY + dh * 0.32f))
        bmpPaint.alpha = pose.alpha
        canvas.drawBitmap(bmp, null, RectF(left, top, left + dw, top + dh), bmpPaint)
        canvas.restore()

        // celebration / happy sparkles
        if (pose.sparkle > 0.05f && !reduceMotion && !still) {
            for (i in 0 until 7) {
                val ph = t * 1.7f + i * 0.9f
                val sx = cx + cos(ph) * dw * 0.52f
                val sy = top + dh * (0.15f + 0.6f * ((ph * 0.37f + i * 0.23f) % 1f))
                val r = (2.2f + 2.4f * abs(sin(ph * 2.3f))) * pose.sparkle * (w / 200f)
                sparkPaint.alpha = (200 * pose.sparkle * abs(sin(ph * 1.9f))).toInt()
                canvas.drawCircle(sx, sy, r, sparkPaint)
            }
        }

        // sleepy z's drifting up
        if (pose.droop > 0.6f && !reduceMotion && !still) {
            for (i in 0 until 3) {
                val ph = (t * 0.45f + i * 0.33f) % 1f
                zPaint.textSize = h * (0.10f + ph * 0.07f)
                zPaint.alpha = ((1f - ph) * 220).toInt()
                canvas.drawText(
                    "z", cx + dw * 0.34f + ph * w * 0.10f,
                    top + dh * 0.22f - ph * h * 0.30f, zPaint
                )
            }
        }
    }
}
