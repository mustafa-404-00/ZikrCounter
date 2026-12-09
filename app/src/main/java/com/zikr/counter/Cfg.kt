package com.zikr.counter

import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableString
import android.text.style.RelativeSizeSpan
import android.widget.TextView

object Cfg {
    const val DEFAULT_TEXT = "اللهم صلِّ وسلِّم على نبينا محمد"
    const val DEFAULT_LABEL = "الصلاة على النبي"

    val dhikrs: List<Pair<String, String>> = listOf(
        Pair("اللهم صلِّ وسلِّم على نبينا محمد", "الصلاة على النبي"),
        Pair("صلى الله عليه وسلم", "صلى الله عليه وسلم"),
        Pair("سبحان الله", "سبحان الله"),
        Pair("الحمد لله", "الحمد لله"),
        Pair("الله أكبر", "الله أكبر"),
        Pair("لا إله إلا الله", "لا إله إلا الله"),
        Pair("أستغفر الله", "أستغفر الله"),
        Pair("سبحان الله وبحمده، سبحان الله العظيم", "سبحان الله وبحمده"),
        Pair("لا حول ولا قوة إلا بالله", "لا حول ولا قوة"),
        Pair("حسبي الله ونعم الوكيل", "حسبي الله"),
        Pair("اللهم إنك عفو تحب العفو فاعف عني", "اللهم إنك عفو")
    )

    val colors = intArrayOf(
        Color.parseColor("#1B7F5C"),
        Color.parseColor("#C9A24B"),
        Color.parseColor("#1E6FD9"),
        Color.parseColor("#D93B3B"),
        Color.parseColor("#7B4FD1"),
        Color.parseColor("#E8832A"),
        Color.parseColor("#2B2B2B"),
        Color.WHITE,
        Color.TRANSPARENT,
        Color.parseColor("#1B7F5C")
    )
    const val GOLD = 1
    const val DARK = 6
    const val WHITE = 7
    const val CLEAR = 8
    const val CUSTOM = 9

    fun colorOf(p: SharedPreferences, idx: Int): Int {
        val i = idx.coerceIn(0, 9)
        return if (i == CUSTOM) p.getInt(Keys.CUSTOM_COLOR, colors[0]) else colors[i]
    }

    fun sizeDp(p: SharedPreferences): Int = p.getInt(Keys.SIZE, 80)

    fun heightPx(p: SharedPreferences, d: Float): Int = (sizeDp(p) * d).toInt()

    fun widthPx(p: SharedPreferences, d: Float): Int {
        val h = sizeDp(p) * d
        return if (p.getInt(Keys.SHAPE, 0) == 2) (h * 1.6f).toInt() else h.toInt()
    }

    private fun shade(col: Int, f: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(col, hsv)
        hsv[2] = (hsv[2] * f).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }

    private fun isLight(col: Int): Boolean {
        val l = 0.299 * Color.red(col) + 0.587 * Color.green(col) + 0.114 * Color.blue(col)
        return l > 150
    }

    fun num(n: Int, arabic: Boolean): String {
        val s = n.toString()
        if (!arabic) return s
        val digits = "٠١٢٣٤٥٦٧٨٩"
        val sb = StringBuilder()
        for (ch in s) {
            if (ch in '0'..'9') sb.append(digits[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun render(tv: TextView, count: Int, p: SharedPreferences) {
        val n = num(count, p.getBoolean(Keys.ARABIC, false))
        if (p.getBoolean(Keys.SHOW_LABEL, false)) {
            var label = p.getString(Keys.LABEL, DEFAULT_LABEL) ?: ""
            if (label.length > 14) label = label.substring(0, 13) + "…"
            if (label.isNotEmpty()) {
                val sp = SpannableString(n + "\n" + label)
                sp.setSpan(
                    RelativeSizeSpan(0.4f), n.length + 1, sp.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                tv.text = sp
                return
            }
        }
        tv.text = n
    }

    fun style(tv: TextView, p: SharedPreferences, d: Float) {
        val size = sizeDp(p)
        val idx = p.getInt(Keys.COLOR, 0).coerceIn(0, 9)
        val fill = colorOf(p, idx)
        val shape = p.getInt(Keys.SHAPE, 0)

        val g = GradientDrawable()
        if (shape == 0) {
            g.shape = GradientDrawable.OVAL
        } else {
            g.shape = GradientDrawable.RECTANGLE
            g.cornerRadius = if (shape == 1) size * d * 0.24f else size * d / 2f
        }

        if (idx == CLEAR) {
            g.setColor(Color.TRANSPARENT)
        } else if (p.getBoolean(Keys.GRADIENT, false)) {
            g.setOrientation(GradientDrawable.Orientation.TL_BR)
            g.setColors(intArrayOf(shade(fill, 1.3f), shade(fill, 0.7f)))
        } else {
            g.setColor(fill)
        }

        val bw = p.getInt(Keys.BORDER_W, 0)
        if (bw > 0) {
            g.setStroke((bw * d).toInt(), colorOf(p, p.getInt(Keys.BORDER_C, GOLD)))
        } else if (idx == CLEAR) {
            g.setStroke((3 * d).toInt(), Color.WHITE)
        }
        tv.background = g

        if (idx == CLEAR) {
            tv.setTextColor(Color.WHITE)
            tv.setShadowLayer(6f, 0f, 0f, Color.BLACK)
        } else {
            tv.setTextColor(if (isLight(fill)) Color.parseColor("#222222") else Color.WHITE)
            tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }

        val face: Typeface = when (p.getInt(Keys.FONT, 1)) {
            0 -> Typeface.DEFAULT
            2 -> Typeface.SERIF
            3 -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            4 -> Fonts.head(tv.context) ?: Typeface.DEFAULT_BOLD
            else -> Typeface.DEFAULT_BOLD
        }
        tv.setTypeface(face)

        tv.textSize = size * 0.28f * p.getInt(Keys.TEXT_SCALE, 100) / 100f
        tv.alpha = p.getInt(Keys.ALPHA, 90) / 100f
    }
}
