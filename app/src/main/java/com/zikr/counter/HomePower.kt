package com.zikr.counter

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

object HomePower {

    fun build(a: MainActivity): View {
        val ui = a.ui
        if (a.prefs.getBoolean(Keys.PAUSED, false)) Prefs.setBool(a, Keys.PAUSED, false)
        val soft = ui.pal.sub

        val ctl = ui.homeCard()
        ctl.orientation = LinearLayout.HORIZONTAL
        ctl.gravity = Gravity.CENTER_VERTICAL

        val power = FrameLayout(a)
        val powerIcon = ui.ic(Icons2.POWER, ui.pal.onAccent)
        power.addView(powerIcon, FrameLayout.LayoutParams(ui.dp(34), ui.dp(34), Gravity.CENTER))
        ctl.addView(power, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        val status = ui.tv("", 22f, ui.pal.text, true)
        val hint = ui.tv("", 13f, soft, false)
        texts.addView(ui.tv("يقين", 13.5f, soft, false))
        texts.addView(status, ui.lp(2))
        texts.addView(hint, ui.lp(2))
        val tpar = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tpar.marginStart = ui.dp(16)
        ctl.addView(texts, tpar)

        fun applyState() {
            val on = OverlayService.instance != null
            val bg = GradientDrawable()
            bg.shape = GradientDrawable.OVAL
            bg.setColor(if (on) ui.pal.accent else ui.pal.chip)
            power.background = bg
            powerIcon.setTint(if (on) ui.pal.onAccent else ui.pal.sub)
            status.text = if (on) "الدايرة شغّالة" else "الدايرة متوقفة"
            hint.text = if (on) "اضغط الزر لإيقافها" else "اضغط الزر لتشغيلها فوق التطبيقات"
        }

        applyState()
        power.setOnClickListener {
            if (OverlayService.instance != null) {
                a.stopOverlay()
            } else {
                Prefs.setBool(a, Keys.PAUSED, false)
                a.startOverlay()
            }
            power.postDelayed({ applyState() }, 500)
            power.postDelayed({ applyState() }, 1500)
        }
        a.homeHook = { applyState() }
        return ctl
    }
}
