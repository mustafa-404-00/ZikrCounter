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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class Ui(private val a: Activity) {

    companion object {
        /**
         * Every group on every page starts CLOSED — nothing opens by
         * itself and distracts. The user taps a section to see inside.
         * The only memory is across an appearance refresh (picking a
         * theme/colour in place), so the section he is standing in
         * stays open under his finger; switching pages folds all.
         */
        private val openGroups = HashSet<String>()
        private val liveGroups = ArrayList<Triple<String, View, View>>()

        fun foldAllGroups() {
            openGroups.clear()
            for ((_, body, arrow) in liveGroups) {
                body.visibility = View.GONE
                arrow.rotation = 0f
            }
        }
    }

    private val p0 = Prefs.of(a)
    val d: Float = a.resources.displayMetrics.density
    val black: Boolean = p0.getInt(Keys.MODE, 0) == 3
    /** Living theme: 0 none, 1 Prayer Sky, 2 Mihrab, 3 Garden, 4 Sea. */
    val living: Int = p0.getInt(Keys.LIVING, 0).coerceIn(0, 4)
    /** Elderly mode: bigger text/targets, clearer contrast, advanced groups folded. */
    val elderly: Boolean = p0.getBoolean("elderly", false)
    val fontScale: Float = if (elderly) 1.3f else 1f
    val dark: Boolean = living > 0 || computeDark()
    val pal: Pal = run {
        val idx = p0.getInt(Keys.THEME, 0)
        val custom = p0.getInt(Keys.THEME_CUSTOM, 0)
        when {
            living > 0 && idx == Themes.CUSTOM && custom != 0 ->
                Themes.livingPalCustom(custom)
            living > 0 -> Themes.livingPal(idx)
            idx == Themes.CUSTOM && custom != 0 ->
                Themes.buildCustom(custom, dark, black)
            else -> Themes.build(idx, dark, black)
        }
    }
    val bodyFace: Typeface = Fonts.body(a) ?: Typeface.create("sans-serif", Typeface.NORMAL)
    val headFace: Typeface = Fonts.head(a) ?: Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val boldFace: Typeface = Typeface.create(bodyFace, Typeface.BOLD)

    private fun computeDark(): Boolean {
        val mode = p0.getInt(Keys.MODE, 0)
        if (mode == 1) return false
        if (mode == 2 || mode == 3) return true
        val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return night == Configuration.UI_MODE_NIGHT_YES
    }

    fun dp(v: Int): Int = (v * d).toInt()

    fun c(hex: String): Int = Color.parseColor(hex)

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
        // cap the scale on huge display numbers so they never overflow
        t.textSize = if (size >= 40f) size * (1f + (fontScale - 1f) * 0.4f) else size * fontScale
        t.setTextColor(color)
        t.typeface = if (head) headFace else bodyFace
        return t
    }

    fun note(text: String): TextView =
        tv(text, 12.5f, if (elderly) pal.text else pal.sub, false)

    fun ic(spec: String, color: Int): IconView = IconView(a, spec, color)

    fun lp(top: Int, h: Int = LinearLayout.LayoutParams.WRAP_CONTENT): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h)
        p.topMargin = dp(top)
        return p
    }

    fun pageRoot(): LinearLayout {
        val r = LinearLayout(a)
        r.orientation = LinearLayout.VERTICAL
        r.setPadding(dp(14), dp(14), dp(14), dp(20))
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
        box.setPadding(dp(4), 0, dp(4), 0)
        box.addView(tv(title, 32f, pal.text, true))
        if (sub != null) box.addView(note(sub), lp(2))
        return box
    }

    fun hero(title: String, sub: String): LinearLayout {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, pal.accent2)
        )
        g.cornerRadius = dp(28).toFloat()
        box.background = g
        box.setPadding(dp(22), dp(24), dp(22), dp(24))
        box.addView(tv(title, 32f, pal.onAccent, true))
        box.addView(tv(sub, 15f, withAlpha(pal.onAccent, 220), false), lp(6))
        return box
    }

    /** One unified surface for every home card below the adhan hero:
        the selected theme palette, nothing card-specific. */
    fun homeCard(): LinearLayout {
        val l = LinearLayout(a)
        l.orientation = LinearLayout.VERTICAL
        l.background = round(pal.card, pal.radius + 4, pal.line)
        l.elevation = dp(3).toFloat()
        l.setPadding(dp(18), dp(16), dp(18), dp(16))
        return l
    }

    fun card(): LinearLayout {
        val l = LinearLayout(a)
        l.orientation = LinearLayout.VERTICAL
        l.background = round(pal.card, pal.radius, pal.line)
        if (!dark) l.elevation = dp(2).toFloat()
        l.setPadding(dp(16), dp(16), dp(16), dp(16))
        return l
    }

    fun group(
        iconSpec: String?,
        title: String,
        sub: String?,
        expanded: Boolean,
        build: (LinearLayout) -> Unit
    ): LinearLayout {
        val card = card()
        card.setPadding(0, 0, 0, 0)

        val head = LinearLayout(a)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(14), dp(if (elderly) 16 else 10), dp(14), dp(if (elderly) 16 else 10))

        if (iconSpec != null) {
            val tile = FrameLayout(a)
            tile.background = round(withAlpha(pal.accent, 38), 14)
            tile.addView(
                ic(iconSpec, pal.accent),
                FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            )
            val tp = LinearLayout.LayoutParams(dp(38), dp(38))
            tp.marginEnd = dp(12)
            head.addView(tile, tp)
        }

        val titles = LinearLayout(a)
        titles.orientation = LinearLayout.VERTICAL
        titles.addView(tv(title, 17.5f, pal.text, true))
        if (sub != null) titles.addView(note(sub))
        head.addView(titles, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val arrow = ic(Icons.CHEVRON, pal.sub)
        arrow.rotation = 0f
        head.addView(arrow, LinearLayout.LayoutParams(dp(24), dp(24)))

        val body = LinearLayout(a)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(14), 0, dp(14), dp(12))
        build(body)
        // Closed by default on every page, whatever the caller asked;
        // only a section the user himself opened (and is still
        // standing in across an appearance refresh) starts open.
        val startOpen = title in openGroups
        body.visibility = if (startOpen) View.VISIBLE else View.GONE
        arrow.rotation = if (startOpen) 180f else 0f
        liveGroups.removeAll { it.second === body }
        liveGroups.add(Triple(title, body, arrow))

        head.setOnClickListener {
            val open = body.visibility != View.VISIBLE
            if (open) openGroups.add(title) else openGroups.remove(title)
            if (open) {
                body.alpha = 0f
                body.scaleY = 0.92f
                body.pivotY = 0f
                body.visibility = View.VISIBLE
                body.animate().alpha(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(android.view.animation.OvershootInterpolator(1.2f)).start()
            } else {
                body.visibility = View.GONE
            }
            arrow.animate().rotation(if (open) 180f else 0f).setDuration(200).start()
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
        onDone: ((Int) -> Unit)? = null,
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
            override fun onStopTrackingTouch(s: SeekBar?) { onDone?.invoke(bar.progress) }
        })
        box.addView(row, lp(10))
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
        row.setPadding(0, dp(if (elderly) 12 else 6), 0, dp(if (elderly) 12 else 6))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(tv(title, 15.5f, pal.text, false))
        if (sub != null) texts.addView(note(sub))

        val sw = Switch(a)
        if (elderly) { sw.scaleX = 1.25f; sw.scaleY = 1.25f }
        sw.isChecked = checked
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(pal.accent, pal.sub))
        sw.trackTintList = ColorStateList(
            states,
            intArrayOf(withAlpha(pal.accent, 110), withAlpha(pal.sub, 90))
        )
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }

        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        box.addView(row)
    }

    fun addChoices(
        box: LinearLayout,
        title: String,
        options: List<String>,
        selected: Int,
        onPick: (Int) -> Unit
    ) {
        box.addView(tv(title, 15f, pal.text, false), lp(10))

        val wrap = LinearLayout(a)
        wrap.orientation = LinearLayout.HORIZONTAL
        wrap.background = round(pal.chip, 16)
        wrap.setPadding(dp(4), dp(4), dp(4), dp(4))

        val chips = ArrayList<TextView>()
        for (i in options.indices) {
            val ch = tv(options[i], 13.5f, pal.text, false)
            ch.gravity = Gravity.CENTER
            ch.setPadding(dp(2), dp(if (elderly) 13 else 8), dp(2), dp(if (elderly) 13 else 8))
            wrap.addView(ch, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            chips.add(ch)
        }

        fun paint(sel: Int) {
            for (i in chips.indices) {
                val on = i == sel
                chips[i].background = if (on) round(pal.accent, 12) else null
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
        box.addView(wrap, lp(6))
    }

    // kind: 0 = filled, 1 = tonal, 2 = danger tonal
    fun btn(label: String, kind: Int): Button {
        val b = object : Button(a) {
            override fun performClick(): Boolean {
                    return super.performClick()
            }
        }
        b.text = label
        b.textSize = 15f * fontScale
        b.typeface = boldFace
        b.isAllCaps = false
        b.minimumHeight = dp(if (elderly) 64 else 50)
        b.stateListAnimator = null
        if (kind == 0) {
            b.setTextColor(pal.onAccent)
            b.background = round(pal.accent, 16)
        } else {
            val col = if (kind == 2) c("#E0443A") else pal.accent
            b.setTextColor(col)
            b.background = round(withAlpha(col, 36), 16)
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
