package com.zikr.counter

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class Ui(private val a: Activity) {

    val d: Float = a.resources.displayMetrics.density
    val pal: Pal = Themes.get(Prefs.of(a).getInt(Keys.THEME, 0))

    fun dp(v: Int): Int = (v * d).toInt()

    fun c(hex: String): Int = Color.parseColor(hex)

    fun darken(col: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(col, hsv)
        hsv[2] = hsv[2] * 0.65f
        return Color.HSVToColor(hsv)
    }

    fun withAlpha(col: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(col), Color.green(col), Color.blue(col))

    fun round(color: Int, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    fun lp(top: Int, h: Int = LinearLayout.LayoutParams.WRAP_CONTENT): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h)
        p.topMargin = dp(top)
        return p
    }

    fun card(): LinearLayout {
        val l = LinearLayout(a)
        l.orientation = LinearLayout.VERTICAL
        l.background = round(pal.card, 18)
        l.setPadding(dp(16), dp(14), dp(16), dp(16))
        return l
    }

    fun banner(title: String, sub: String): LinearLayout {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, darken(pal.accent))
        )
        g.cornerRadius = dp(24).toFloat()
        box.background = g
        box.setPadding(dp(20), dp(24), dp(20), dp(24))
        val t = TextView(a)
        t.text = title
        t.textSize = 28f
        t.setTypeface(null, Typeface.BOLD)
        t.setTextColor(Color.WHITE)
        t.gravity = Gravity.CENTER
        val s = TextView(a)
        s.text = sub
        s.textSize = 15f
        s.setTextColor(pal.gold)
        s.gravity = Gravity.CENTER
        box.addView(t)
        box.addView(s, lp(8))
        return box
    }

    fun section(text: String): TextView {
        val t = TextView(a)
        t.text = text
        t.textSize = 18f
        t.setTypeface(null, Typeface.BOLD)
        t.setTextColor(pal.accent)
        return t
    }

    fun label(text: String): TextView {
        val t = TextView(a)
        t.text = text
        t.textSize = 15f
        t.setTextColor(pal.text)
        return t
    }

    fun note(text: String): TextView {
        val t = TextView(a)
        t.text = text
        t.textSize = 12f
        t.setTextColor(pal.sub)
        return t
    }

    fun addSlider(
        box: LinearLayout,
        title: String,
        limit: Int,
        start: Int,
        fmt: (Int) -> String,
        onChange: (Int) -> Unit
    ) {
        val lab = label(title + ": " + fmt(start))
        val bar = SeekBar(a)
        bar.max = limit
        bar.progress = start
        bar.progressTintList = ColorStateList.valueOf(pal.accent)
        bar.thumbTintList = ColorStateList.valueOf(pal.accent)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                lab.text = title + ": " + fmt(p)
                onChange(p)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(lab, lp(12))
        box.addView(bar)
    }

    fun addSwitch(
        box: LinearLayout,
        title: String,
        sub: String?,
        checked: Boolean,
        onChange: (Boolean) -> Unit
    ) {
        val sw = Switch(a)
        sw.text = title
        sw.textSize = 15f
        sw.setTextColor(pal.text)
        sw.isChecked = checked
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(pal.accent, c("#B8C0BC")))
        sw.trackTintList = ColorStateList(states, intArrayOf(withAlpha(pal.accent, 110), c("#D9DEDB")))
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }
        box.addView(sw, lp(10))
        if (sub != null) {
            box.addView(note(sub))
        }
    }

    fun addChoices(
        box: LinearLayout,
        title: String,
        options: List<String>,
        selected: Int,
        onPick: (Int) -> Unit
    ) {
        box.addView(label(title), lp(14))

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val chips = ArrayList<TextView>()
        for (i in options.indices) {
            val ch = TextView(a)
            ch.text = options[i]
            ch.textSize = 13f
            ch.gravity = Gravity.CENTER
            ch.setPadding(dp(6), dp(10), dp(6), dp(10))
            val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            p.setMargins(dp(3), 0, dp(3), 0)
            row.addView(ch, p)
            chips.add(ch)
        }

        fun paint(sel: Int) {
            for (i in chips.indices) {
                val on = i == sel
                chips[i].background = round(if (on) pal.accent else pal.chip, 12)
                chips[i].setTextColor(if (on) Color.WHITE else pal.text)
            }
        }

        paint(selected)
        for (i in chips.indices) {
            chips[i].setOnClickListener {
                paint(i)
                onPick(i)
            }
        }
        box.addView(row, lp(8))
    }

    // kind: 0 = filled, 1 = outline, 2 = danger outline
    fun btn(label: String, kind: Int): Button {
        val b = Button(a)
        b.text = label
        b.textSize = 15f
        b.isAllCaps = false
        b.minimumHeight = dp(48)
        if (kind == 0) {
            b.setTextColor(Color.WHITE)
            b.background = round(pal.accent, 14)
        } else {
            val col = if (kind == 2) c("#C0392B") else pal.accent
            b.setTextColor(col)
            val g = round(pal.card, 14)
            g.setStroke(dp(2), col)
            b.background = g
        }
        return b
    }
}
