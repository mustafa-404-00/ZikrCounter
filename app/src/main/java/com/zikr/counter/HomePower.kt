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
        val soft = ui.withAlpha(Color.WHITE, 215)
        val navy = Color.parseColor("#0F2A52")

        val ctl = LinearLayout(a)
        ctl.orientation = LinearLayout.HORIZONTAL
        ctl.gravity = Gravity.CENTER_VERTICAL
        ctl.background = SkyDrawable(SkyPhase.now(a), 1, ui.d, ui.dp(28).toFloat())
        ctl.elevation = ui.dp(3).toFloat()
        ctl.setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(16))

        val power = FrameLayout(a)
        val powerIcon = ui.ic(Icons2.POWER, navy)
        power.addView(powerIcon, FrameLayout.LayoutParams(ui.dp(34), ui.dp(34), Gravity.CENTER))
        ctl.addView(power, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        val status = ui.tv("", 22f, Color.WHITE, true)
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
            bg.setColor(if (on) Color.WHITE else ui.withAlpha(Color.WHITE, 70))
            power.background = bg
            powerIcon.setTint(if (on) navy else Color.WHITE)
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
