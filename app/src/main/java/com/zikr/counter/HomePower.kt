package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

object HomePower {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val pal = ui.pal
        if (a.prefs.getBoolean(Keys.PAUSED, false)) Prefs.setBool(a, Keys.PAUSED, false)

        val wrap = LinearLayout(a)
        wrap.orientation = LinearLayout.VERTICAL

        val ctl = LinearLayout(a)
        ctl.orientation = LinearLayout.HORIZONTAL
        ctl.gravity = Gravity.CENTER_VERTICAL
        val cg = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(pal.accent, pal.accent2))
        cg.cornerRadius = ui.dp(28).toFloat()
        ctl.background = cg
        if (!ui.dark) ctl.elevation = ui.dp(3).toFloat()
        ctl.setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(16))

        val power = FrameLayout(a)
        val powerIcon = ui.ic(Icons2.POWER, pal.accent)
        power.addView(powerIcon, FrameLayout.LayoutParams(ui.dp(34), ui.dp(34), Gravity.CENTER))
        ctl.addView(power, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        val soft = ui.withAlpha(pal.onAccent, 215)
        val status = ui.tv("", 22f, pal.onAccent, true)
        val hint = ui.tv("", 13f, soft, false)
        texts.addView(ui.tv("عداد الأذكار", 13.5f, soft, false))
        texts.addView(status, ui.lp(2))
        texts.addView(hint, ui.lp(2))
        val tpar = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tpar.marginStart = ui.dp(16)
        ctl.addView(texts, tpar)

        fun applyState() {
            val on = OverlayService.instance != null
            val bg = GradientDrawable()
            bg.shape = GradientDrawable.OVAL
            bg.setColor(if (on) pal.onAccent else ui.withAlpha(pal.onAccent, 60))
            power.background = bg
            powerIcon.setTint(if (on) pal.accent else pal.onAccent)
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
        wrap.addView(ctl)

        val pv = TextView(a)
        pv.gravity = Gravity.CENTER
        val pbox = FrameLayout(a)
        pbox.background = ui.round(pal.preview, 28)
        pbox.addView(pv, FrameLayout.LayoutParams(ui.dp(80), ui.dp(80), Gravity.CENTER))
        a.registerPreview(pv)
        wrap.addView(pbox, ui.lp(12, ui.dp(150)))
        return wrap
    }
}
