package com.zikr.counter

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

object K3 {
    const val BG_IMG = "bg_img"
    const val BG_DIM = "bg_dim"
    const val VOL_COUNT = "vol_count"
}

object ImageBg {
    private var cached: Bitmap? = null
    private var stamp = 0L

    fun file(c: Context): File = File(c.filesDir, "circle_bg.img")

    fun exists(c: Context): Boolean = file(c).exists()

    fun save(c: Context, uri: Uri): Boolean {
        return try {
            val ins = c.contentResolver.openInputStream(uri)
            if (ins == null) {
                false
            } else {
                val tmp = File(c.filesDir, "circle_bg.tmp")
                val out = FileOutputStream(tmp)
                ins.copyTo(out)
                out.close()
                ins.close()
                val opt = BitmapFactory.Options()
                opt.inJustDecodeBounds = true
                BitmapFactory.decodeFile(tmp.absolutePath, opt)
                if (opt.outWidth <= 0 || opt.outHeight <= 0) {
                    tmp.delete()
                    false
                } else {
                    val dest = file(c)
                    dest.delete()
                    tmp.renameTo(dest)
                    cached = null
                    true
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    fun remove(c: Context) {
        file(c).delete()
        cached = null
    }

    fun load(c: Context): Bitmap? {
        val f = file(c)
        if (!f.exists()) return null
        val cur = cached
        if (cur != null && stamp == f.lastModified()) return cur
        return try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.absolutePath, o)
            var sample = 1
            val minSide = minOf(o.outWidth, o.outHeight)
            while (minSide / (sample * 2) >= 400) sample *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = sample
            val raw = BitmapFactory.decodeFile(f.absolutePath, o2)
            if (raw == null) {
                null
            } else {
                val s = minOf(raw.width, raw.height)
                val sq = Bitmap.createBitmap(raw, (raw.width - s) / 2, (raw.height - s) / 2, s, s)
                val out = Bitmap.createScaledBitmap(sq, 400, 400, true)
                cached = out
                stamp = f.lastModified()
                out
            }
        } catch (e: Exception) {
            null
        }
    }
}

class ImageShapeDrawable(
    private val bmp: Bitmap,
    private val shape: Int,
    private val dim: Int
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    private val m = Matrix()

    override fun draw(canvas: Canvas) {
        val b = bounds
        rect.set(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat())
        val s = maxOf(rect.width() / bmp.width, rect.height() / bmp.height)
        m.reset()
        m.setScale(s, s)
        m.postTranslate(
            rect.left + (rect.width() - bmp.width * s) / 2f,
            rect.top + (rect.height() - bmp.height * s) / 2f
        )
        shader.setLocalMatrix(m)
        paint.shader = shader
        dimPaint.color = Color.argb(dim * 255 / 100, 0, 0, 0)
        if (shape == 0) {
            canvas.drawOval(rect, paint)
            canvas.drawOval(rect, dimPaint)
        } else {
            val r = if (shape == 1) rect.height() * 0.24f else rect.height() / 2f
            canvas.drawRoundRect(rect, r, r, paint)
            canvas.drawRoundRect(rect, r, r, dimPaint)
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

object Fx2 {
    fun style(tv: TextView, p: SharedPreferences, d: Float) {
        Fx.style(tv, p, d)
        if (p.getBoolean(K3.BG_IMG, false)) {
            val bmp = ImageBg.load(tv.context)
            if (bmp != null) {
                tv.background = ImageShapeDrawable(
                    bmp, p.getInt(Keys.SHAPE, 0), p.getInt(K3.BG_DIM, 25)
                )
                tv.setTextColor(Color.WHITE)
                tv.setShadowLayer(6f, 0f, 0f, Color.BLACK)
            }
        }
    }
}

object ExtraCircle {

    private fun keyServiceOn(c: Context): Boolean {
        val s = Settings.Secure.getString(
            c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        return s != null && s.contains(c.packageName + "/")
    }

    fun addTo(a: MainActivity, root: LinearLayout) {
        val ui = a.ui
        val prefs = a.prefs

        root.addView(
            ui.group(Icons.SHAPE, "صورة خلفية للدايرة", "اختار صورة من موبايلك", false) { b ->
                ui.addSwitch(
                    b, "استخدام الصورة", "الصورة بتتقص على شكل الدايرة",
                    prefs.getBoolean(K3.BG_IMG, false)
                ) { v ->
                    if (v && !ImageBg.exists(a)) {
                        Toast.makeText(a, "اختار صورة الأول", Toast.LENGTH_SHORT).show()
                        a.pickFile(105, "image/*")
                    } else {
                        Prefs.setBool(a, K3.BG_IMG, v)
                        a.refreshPreviews()
                    }
                }
                val pick = ui.btn("اختيار صورة", 0)
                pick.setOnClickListener { a.pickFile(105, "image/*") }
                b.addView(pick, ui.lp(8, ui.dp(50)))
                ui.addSlider(
                    b, "تعتيم الصورة", 80,
                    prefs.getInt(K3.BG_DIM, 25).coerceIn(0, 80),
                    { p -> p.toString() + "%" }
                ) { p ->
                    Prefs.setInt(a, K3.BG_DIM, p)
                    a.refreshPreviews()
                }
                val rm = ui.btn("إزالة الصورة", 2)
                rm.setOnClickListener {
                    ImageBg.remove(a)
                    Prefs.setBool(a, K3.BG_IMG, false)
                    a.recreate()
                }
                b.addView(rm, ui.lp(12, ui.dp(50)))
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.WAVE, "العد بأزرار الصوت", "رفع الصوت = عدّة، خفض الصوت = تراجع", false) { b ->
                val on = keyServiceOn(a)
                b.addView(
                    ui.note(if (on) "✅ خدمة أزرار الصوت شغالة" else "⚠️ خدمة أزرار الصوت مش مفعّلة"),
                    ui.lp(4)
                )
                ui.addSwitch(
                    b, "تفعيل العد بأزرار الصوت", "شغّال والدايرة ظاهرة بس، ولما تختفي الأزرار ترجع طبيعية",
                    prefs.getBoolean(K3.VOL_COUNT, false)
                ) { v -> Prefs.setBool(a, K3.VOL_COUNT, v) }
                val acc = ui.btn("فتح إعدادات إمكانية الوصول", 0)
                acc.setOnClickListener {
                    try {
                        a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    } catch (e: Exception) {
                    }
                }
                b.addView(acc, ui.lp(10, ui.dp(50)))
                b.addView(
                    ui.note("1) ادخل «التطبيقات المثبّتة» وشغّل «عداد الأذكار - أزرار الصوت»"),
                    ui.lp(12)
                )
                b.addView(
                    ui.note("2) لو الخيار رمادي: من معلومات التطبيق دوس ⋮ واختار «السماح بالإعدادات المقيّدة»، وارجع شغّله"),
                    ui.lp(6)
                )
                b.addView(
                    ui.note("3) لو أوبو قفلت الخدمة: استثني التطبيق من توفير البطارية من صفحة الذكر"),
                    ui.lp(6)
                )
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.HOME, "ويدجت الشاشة الرئيسية", "عدّ من غير ما تفتح التطبيق", false) { b ->
                b.addView(
                    ui.note("اضغط مطولاً على مكان فاضي في الشاشة الرئيسية، اختار Widgets، وضيف «عداد الأذكار»."),
                    ui.lp(4)
                )
                b.addView(
                    ui.note("الضغط على الويدجت بيعدّ عدّة، ولو الدايرة شغالة بتتحسب الأهداف والسلسلة كمان."),
                    ui.lp(6)
                )
            }, ui.lp(12)
        )
    }
}
