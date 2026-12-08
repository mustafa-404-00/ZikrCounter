package com.zikr.counter

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import java.io.File

class Pal(
    val name: String,
    val dark: Boolean,
    val bg: Int,
    val card: Int,
    val text: Int,
    val sub: Int,
    val accent: Int,
    val onAccent: Int,
    val gold: Int,
    val preview: Int,
    val chip: Int,
    val line: Int
)

class Fam(val name: String, val accent: Int)

object Themes {
    val fams: List<Fam> = listOf(
        Fam("الواحة", Color.parseColor("#1B7F5C")),
        Fam("الفيروز", Color.parseColor("#0F8B8D")),
        Fam("الياقوت", Color.parseColor("#2F6FDE")),
        Fam("الأرجوان", Color.parseColor("#7B4FD1")),
        Fam("الورد", Color.parseColor("#C2477A")),
        Fam("العنبر", Color.parseColor("#B8872B")),
        Fam("الرمال", Color.parseColor("#A9722F")),
        Fam("الزيتون", Color.parseColor("#6B7F2A")),
        Fam("العقيق", Color.parseColor("#C0392B")),
        Fam("الفولاذ", Color.parseColor("#4F5D63"))
    )

    private fun hsv(h: Float, s: Float, v: Float): Int =
        Color.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))

    fun build(famIdx: Int, dark: Boolean): Pal {
        val f = fams[famIdx.coerceIn(0, fams.size - 1)]
        val h = FloatArray(3)
        Color.colorToHSV(f.accent, h)
        val hue = h[0]
        val sat = h[1]
        val value = h[2]
        return if (!dark) {
            Pal(
                f.name, false,
                hsv(hue, 0.06f, 0.97f),
                Color.WHITE,
                hsv(hue, 0.40f, 0.17f),
                hsv(hue, 0.18f, 0.45f),
                f.accent,
                Color.WHITE,
                Color.parseColor("#C9A24B"),
                hsv(hue, 0.60f, 0.22f),
                hsv(hue, 0.10f, 0.93f),
                hsv(hue, 0.12f, 0.88f)
            )
        } else {
            Pal(
                f.name, true,
                hsv(hue, 0.35f, 0.08f),
                hsv(hue, 0.30f, 0.14f),
                hsv(hue, 0.04f, 0.94f),
                hsv(hue, 0.12f, 0.66f),
                hsv(hue, sat * 0.8f, maxOf(value, 0.88f)),
                hsv(hue, 0.60f, 0.10f),
                Color.parseColor("#E0B95A"),
                hsv(hue, 0.40f, 0.05f),
                hsv(hue, 0.30f, 0.21f),
                hsv(hue, 0.28f, 0.22f)
            )
        }
    }
}

object Fonts {
    fun uiFile(c: Context): File = File(c.filesDir, "ui_font.ttf")

    fun custom(c: Context): Typeface? {
        val f = uiFile(c)
        if (!f.exists()) return null
        return try {
            Typeface.createFromFile(f)
        } catch (e: Exception) {
            null
        }
    }
}
