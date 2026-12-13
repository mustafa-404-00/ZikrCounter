package com.zikr.counter

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

object HomePage {

    private fun tile(a: MainActivity, num: String, label: String, col: Int): View {
        val ui = a.ui
        val t = ui.card()
        t.gravity = Gravity.CENTER
        t.setPadding(ui.dp(8), ui.dp(14), ui.dp(8), ui.dp(14))
        val n = ui.tv(num, 24f, col, true)
        n.gravity = Gravity.CENTER
        val l = ui.note(label)
        l.gravity = Gravity.CENTER
        t.addView(n)
        t.addView(l)
        return t
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val pal = ui.pal
        Counters.ensure(a)
        val root = ui.pageRoot()

        // ------------------------------------------------ control card
        val ctl = LinearLayout(a)
        ctl.orientation = LinearLayout.HORIZONTAL
        ctl.gravity = Gravity.CENTER_VERTICAL
        val cg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, pal.accent2)
        )
        cg.cornerRadius = ui.dp(32).toFloat()
        ctl.background = cg
        if (!ui.dark) ctl.elevation = ui.dp(4).toFloat()
        ctl.setPadding(ui.dp(22), ui.dp(22), ui.dp(22), ui.dp(22))

        val power = FrameLayout(a)
        val powerIcon = ui.ic(Icons2.POWER, pal.accent)
        power.addView(powerIcon, FrameL
