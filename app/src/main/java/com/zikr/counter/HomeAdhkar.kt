package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

object HomeAdhkar {

    private fun mini(a: MainActivity, label: String, st: Pair<Int, Int>): LinearLayout {
        val ui = a.ui
        val pal = ui.pal
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val ratio = if (st.second == 0) 0f else st.first.toFloat() / st.second
        box.addView(ui.tv(label + "  " + st.first + "/" + st.second, 12.5f, ui.withAlpha(pal.onAccent, 215), false))
        box.addView(
            LineBar(a, ratio, ui.withAlpha(pal.onAccent, 70), pal.onAccent),
            ui.lp(5, ui.dp(6))
        )
        return box
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val pal = ui.pal

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val g = GradientDrawable(GradientDrawable.Orientation.TR_BL, intArrayOf(pal.accent, pal.accent2))
        g.cornerRadius = ui.dp(28).toFloat()
        row.background = g
        if (!ui.dark) row.elevation = ui.dp(3).toFloat()
        row.setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(16))

        val mark = FrameLayout(a)
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.OVAL
        bg.setColor(pal.onAccent)
        mark.background = bg
        val em = TextView(a)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        em.text = if (hour < 15) "☀️" else "🌙"
        em.textSize = 30f
        em.gravity = Gravity.CENTER
        mark.addView(
            em,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        row.addView(mark, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(ui.tv("أذكار الصباح والمساء", 19f, pal.onAccent, true))
        val bars = LinearLayout(a)
        bars.orientation = LinearLayout.HORIZONTAL
        val b1 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        b1.marginEnd = ui.dp(8)
        val b2 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        bars.addView(mini(a, "الصباح", AdhkarStore.stat(a, 0)), b1)
        bars.addView(mini(a, "المساء", AdhkarStore.stat(a, 1)), b2)
        texts.addView(bars, ui.lp(8))
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginStart = ui.dp(16)
        row.addView(texts, lp)

        val arrow = ui.ic(Icons.CHEVRON, pal.onAccent)
        arrow.rotation = 90f
        row.addView(arrow, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))

        row.setOnClickListener { a.openSub(AdhkarPage.build(a)) }
        ui.ripple(row)
        return row
    }
}
