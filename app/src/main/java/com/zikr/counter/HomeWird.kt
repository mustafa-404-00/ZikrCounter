package com.zikr.counter

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

object HomeWird {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val min = maxOf(1, a.prefs.getInt(K2.DAILY_MIN, 33))
        val today = Stats.today(a)
        val frac = minOf(1f, today.toFloat() / min)
        val soft = ui.pal.sub

        val row = ui.homeCard()
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val ring = RingView(
            a, frac, (frac * 100).toInt().toString() + "%",
            ui.pal.accent, ui.pal.chip, ui.headFace
        )
        row.addView(ring, LinearLayout.LayoutParams(ui.dp(76), ui.dp(76)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        val msg = when {
            today >= min -> "ما شاء الله، كمّلت وردك 🎉"
            today == 0 -> "ابدأ وردك على بركة الله"
            else -> "فاضل " + (min - today) + " عدّة وتكمّل وردك"
        }
        texts.addView(ui.tv("وردك النهارده", 13.5f, soft, false))
        texts.addView(ui.tv(today.toString() + " / " + min, 26f, ui.pal.text, true), ui.lp(2))
        texts.addView(ui.tv(msg, 13f, soft, false), ui.lp(2))
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginStart = ui.dp(16)
        row.addView(texts, lp)

        row.setOnClickListener { a.openSub(StatsPage.build(a)) }
        ui.ripple(row)
        return row
    }
}
