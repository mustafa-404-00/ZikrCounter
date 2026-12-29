package com.zikr.counter

import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout

object AdhanPage {

    fun refresh(a: MainActivity) {
        a.openSub(build(a))
    }

    private fun two(n: Long): String = if (n < 10) "0" + n else n.toString()

    private fun askNotif(a: MainActivity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) {
            a.requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    private fun hero(a: MainActivity): LinearLayout {
        val ui = a.ui
        val pal = ui.pal
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, pal.accent2)
        )
        g.cornerRadius = ui.dp(28).toFloat()
        box.background = g
        box.setPadding(ui.dp(22), ui.dp(20), ui.dp(22), ui.dp(20))

        val soft = ui.withAlpha(pal.onAccent, 215)
        val t1 = ui.tv("", 14f, soft, false)
        val t2 = ui.tv("", 26f, pal.onAccent, true)
        val cd = ui.tv("", 40f, pal.onAccent, true)
        val t3 = ui.tv("", 13.5f, soft, false)
        box.addView(t1)
        box.addView(t2, ui.lp(2))
        box.addView(cd, ui.lp(8))
        box.addView(t3, ui.lp(2))

        val h = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                val nx = AdhanSchedule.next(a, now)
                val left = maxOf(0L, nx.second - now) / 1000L
                t1.text = "الصلاة القادمة • " + AdhanCfg.place(a).name
                t2.text = AdhanSchedule.label(a, nx.first, nx.second) + "  " + AdhanSchedule.clock(a, nx.second)
                cd.text = two(left / 3600) + ":" + two(left % 3600 / 60) + ":" + two(left % 60)
                t3.text = "باقي " + AdhanSchedule.remain(nx.second - now)
                h.postDelayed(this, 1000)
            }
        }
        box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                h.removeCallbacks(tick)
                h.post(tick)
            }

            override fun onViewDetachedFromWindow(v: View) {
                h.removeCallbacks(tick)
            }
        })
        return box
    }

    private fun times(a: MainActivity): LinearLayout {
        val ui = a.ui
        val card = ui.card()
        card.addView(ui.tv("مواقيت اليوم", 19f, ui.pal.text, true))
        val t = AdhanCfg.times(a, 0)
        for (i in 0 until 6) {
            val name = AdhanSchedule.label(a, i, t[i])
            val time = AdhanSchedule.clock(a, t[i])
            if (i == 1) {
                card.addView(ui.tv(name + "   " + time, 14f, ui.pal.sub, false), ui.lp(10))
            } else {
                ui.addSwitch(card, name, time, AdhanCfg.enabled(a, i)) { v ->
                    Prefs.setBool(a, AK.en(i), v)
                }
            }
        }
        return card
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val p = a.prefs
        val root = ui.pageRoot()

        val back = ui.btn("رجوع", 1)
        back.setOnClickListener { a.closeSub() }
        root.addView(back, ui.lp(0, ui.dp(50)))
        root.addView(hero(a), ui.lp(14))

        val master = ui.card()
        ui.addSwitch(
            master, "تشغيل الأذان التلقائي",
            "أذان في وقته وإشعار ثابت بالصلاة القادمة",
            p.getBoolean(AK.ON, false)
        ) { v ->
            Prefs.setBool(a, AK.ON, v)
            if (v) askNotif(a)
            AdhanService.sync(a)
        }
        root.addView(master, ui.lp(14))
        root.addView(Reliability.card(a), ui.lp(14))
        root.addView(times(a), ui.lp(14))

        val re: () -> Unit = { refresh(a) }
        root.addView(AdhanSettings.location(a, re), ui.lp(14))
        root.addView(AdhanSettings.calc(a, re), ui.lp(12))
        root.addView(AdhanLibrary.build(a, re), ui.lp(12))
        root.addView(AdhanAlerts.alerts(a), ui.lp(12))
        root.addView(AdhanAlerts.adjust(a), ui.lp(12))
        return ui.scroll(root)
    }
}
