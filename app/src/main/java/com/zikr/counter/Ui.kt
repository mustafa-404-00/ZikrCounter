package com.zikr.counter

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class Ui(private val a: Activity) {

    private val p0 = Prefs.of(a)
    val d: Float = a.resources.displayMetrics.density
    val dark: Boolean = computeDark()
    val pal: Pal = Themes.build(p0.getInt(Keys.THEME, 0), dark)
    private val custom: Typeface? = Fonts.custom(a)
    val headFace: Typeface = makeHead()
    val bodyFace: Typeface = custom ?: Typeface.create("sans-serif", Typeface.NORMAL)

    private fun computeDark(): Boolean {
        val mode = p0.getInt(Keys.MODE, 0)
        if (mode == 1) return false
        if (mode == 2) return true
        val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return night == Configuration.UI_MODE_NIGHT_YES
    }

    private fun makeHead(): Typeface {
        val c = custom
        if (c != null) return Typeface.create(c, Typeface.BOLD)
        return if (p0.getInt(Keys.UI_FONT, 0) == 1) {
            Typeface.create("sans-serif-black", Typeface.NORMAL)
        } else {
            Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }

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

    fun round(color: Int, r: Int, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(r).toFloat()
        if (stroke != 0) g.setStroke(dp(1), stroke)
        return g
    }

    fun ripple(v: View) {
        v.foreground = RippleDrawable(
            ColorStateList.valueOf(withAlpha(pal.accent, 55)),
            null,
            ColorDrawable(Color.WHITE)
        )
    }

    fun tv(text: String, size: Float, color: Int, head: Boolean): TextView {
        val t = TextView(a)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        t.typeface = if (head) headFace else bodyFace
        return t
    }

    fun note(text: String): TextView = tv(text, 12.5f, pal.sub, false)

    fun lp(top: Int, h: Int = LinearLayout.LayoutParams.WRAP_CONTENT): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h)
        p.topMargin = dp(top)
        return p
    }

    fun pageRoot(): LinearLayout {
        val r = LinearLayout(a)
        r.orientation = LinearLayout.VERTICAL
        r.setPadding(dp(16), dp(18), dp(16), dp(28))
        return r
    }

    fun scroll(root: LinearLayout): ScrollView {
        val s = ScrollView(a)
        s.isVerticalScrollBarEnabled = false
        s.addView(root)
        return s
    }

    fun pageTitle(title: String, sub: String?): LinearLayout {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.addView(tv(title, 32f, pal.text, true))
        if (sub != null) box.addView(note(sub), lp(2))
        return box
    }

    fun banner(title: String, sub: String): LinearLayout {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, darken(pal.accent))
        )
        g.cornerRadius = dp(26).toFloat()
        box.background = g
        box.setPadding(dp(20), dp(26), dp(20), dp(26))
        val t = tv(title, 34f, pal.onAccent, true)
        t.gravity = Gravity.CENTER
        val s = tv(sub, 16f, if (dark) pal.onAccent else pal.gold, true)
        s.gravity = Gravity.CENTER
        box.addView(t)
        box.addView(s, lp(8))
        return box
    }

    fun divider(): View {
        val v = View(a)
        v.setBackgroundColor(pal.line)
        v.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        return v
    }

    fun group(
        title: String,
        sub: String?,
        expanded: Boolean,
        build: (LinearLayout) -> Unit
    ): LinearLayout {
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.background = round(pal.card, 20, pal.line)

        val head = LinearLayout(a)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(18), dp(16), dp(18), dp(16))

        val titles = LinearLayout(a)
        titles.orientation = LinearLayout.VERTICAL
        titles.addView(tv(title, 21f, pal.text, true))
        if (sub != null) titles.addView(note(sub))

        val arrow = tv(if (expanded) "▴" else "▾", 20f, pal.accent, false)
        head.addView(titles, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(arrow)

        val body = LinearLayout(a)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(18), 0, dp(18), dp(16))
        build(body)
        body.visibility = if (expanded) View.VISIBLE else View.GONE

        head.setOnClickListener {
            val open = body.visibility != View.VISIBLE
            if (open) {
                body.alpha = 0f
                body.visibility = View.VISIBLE
                body.animate().alpha(1f).setDuration(200).start()
            } else {
                body.visibility = View.GONE
            }
            arrow.text = if (open) "▴" else "▾"
        }
        ripple(head)

        card.addView(head)
        card.addView(body)
        return card
    }

    fun addSlider(
        box: LinearLayout,
        title: String,
        limit: Int,
        start: Int,
        fmt: (Int) -> String,
        onChange: (Int) -> Unit
    ) {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val t = tv(title, 15.5f, pal.text, false)
        val v = tv(fmt(start), 14.5f, pal.accent, false)
        row.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(v)

        val bar = SeekBar(a)
        bar.max = limit
        bar.progress = start
        bar.progressTintList = ColorStateList.valueOf(pal.accent)
        bar.progressBackgroundTintList = ColorStateList.valueOf(pal.line)
        bar.thumbTintList = ColorStateList.valueOf(pal.accent)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                v.text = fmt(p)
                onChange(p)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(row, lp(14))
        box.addView(bar)
    }

    fun addSwitch(
        box: LinearLayout,
        title: String,
        sub: String?,
        checked: Boolean,
        onChange: (Boolean) -> Unit
    ) {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(10), 0, dp(10))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(tv(title, 15.5f, pal.text, false))
        if (sub != null) texts.addView(note(sub))

        val sw = Switch(a)
        sw.isChecked = checked
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(pal.accent, c("#B8C0BC")))
        sw.trackTintList = ColorStateList(
            states,
            intArrayOf(withAlpha(pal.accent, 110), withAlpha(pal.sub, 90))
        )
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }

        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        box.addView(row)
        box.addView(divider())
    }

    fun addChoices(
        box: LinearLayout,
        title: String,
        options: List<String>,
        selected: Int,
        onPick: (Int) -> Unit
    ) {
        box.addView(tv(title, 15.5f, pal.text, false), lp(14))

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val chips = ArrayList<TextView>()
        for (i in options.indices) {
            val ch = tv(options[i], 13.5f, pal.text, false)
            ch.gravity = Gravity.CENTER
            ch.setPadding(dp(6), dp(11), dp(6), dp(11))
            val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            p.setMargins(dp(3), 0, dp(3), 0)
            row.addView(ch, p)
            chips.add(ch)
        }

        fun paint(sel: Int) {
            for (i in chips.indices) {
                val on = i == sel
                chips[i].background = round(if (on) pal.accent else pal.chip, 12)
                chips[i].setTextColor(if (on) pal.onAccent else pal.text)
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
        b.typeface = bodyFace
        b.isAllCaps = false
        b.minimumHeight = dp(50)
        b.stateListAnimator = null
        if (kind == 0) {
            b.setTextColor(pal.onAccent)
            b.background = round(pal.accent, 14)
        } else {
            val col = if (kind == 2) c("#D6453A") else pal.accent
            b.setTextColor(col)
            val g = round(pal.card, 14)
            g.setStroke(dp(2), col)
            b.background = g
        }
        ripple(b)
        return b
    }

    fun dialog(): AlertDialog.Builder {
        val theme = if (dark) {
            android.R.style.Theme_Material_Dialog_Alert
        } else {
            android.R.style.Theme_Material_Light_Dialog_Alert
        }
        return AlertDialog.Builder(a, theme)
    }
}
