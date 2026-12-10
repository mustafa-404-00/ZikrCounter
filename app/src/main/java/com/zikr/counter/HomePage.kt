package com.zikr.counter

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

object HomePage {

    private fun tile(a: MainActivity, num: String, label: String): View {
        val ui = a.ui
        val t = ui.card()
        t.gravity = Gravity.CENTER
        t.setPadding(ui.dp(8), ui.dp(14), ui.dp(8), ui.dp(14))
        val n = ui.tv(num, 26f, ui.pal.accent, true)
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
        Counters.ensure(a)
        val root = ui.pageRoot()

        root.addView(ui.hero("عداد الأذكار", "«أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ»"))

        val pv = TextView(a)
        pv.gravity = Gravity.CENTER
        val pbox = FrameLayout(a)
        pbox.background = ui.round(ui.pal.preview, 28)
        pbox.addView(pv, FrameLayout.LayoutParams(ui.dp(80), ui.dp(80), Gravity.CENTER))
        a.registerPreview(pv)
        root.addView(pbox, ui.lp(14, ui.dp(190)))

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val start = ui.btn("تشغيل الدايرة", 0)
        start.setOnClickListener { a.startOverlay() }
        val stop = ui.btn("إيقاف", 1)
        stop.setOnClickListener { a.stopOverlay() }
        val p1 = LinearLayout.LayoutParams(0, ui.dp(54), 2f)
        p1.marginEnd = ui.dp(8)
        row.addView(start, p1)
        row.addView(stop, LinearLayout.LayoutParams(0, ui.dp(54), 1f))
        root.addView(row, ui.lp(14))

        val items = Counters.list(a)
        if (items.size > 1) {
            val sel = Counters.selected(a)
            val hs = HorizontalScrollView(a)
            hs.isHorizontalScrollBarEnabled = false
            val chips = LinearLayout(a)
            chips.orientation = LinearLayout.HORIZONTAL
            for (ct in items) {
                val on = ct.idx == sel
                val ch = ui.tv(ct.name, 14f, if (on) ui.pal.onAccent else ui.pal.text, false)
                ch.gravity = Gravity.CENTER
                ch.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
                ch.background = ui.round(if (on) ui.pal.accent else ui.pal.chip, 16)
                ch.setOnClickListener {
                    Counters.switchTo(a, ct.idx)
                    a.recreate()
                }
                val cp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                cp.marginEnd = ui.dp(8)
                chips.addView(ch, cp)
            }
            hs.addView(chips)
            root.addView(hs, ui.lp(14))
        }

        val min = prefs.getInt(K2.DAILY_MIN, 33)
        val tiles = LinearLayout(a)
        tiles.orientation = LinearLayout.HORIZONTAL
        val tvals = arrayOf(
            Stats.today(a).toString(),
            Stats.streak(a, min).toString(),
            Stats.total(a).toString()
        )
        val tlabs = arrayOf("اليوم", "أيام متواصلة", "الإجمالي")
        for (i in 0 until 3) {
            val tp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            tp.marginStart = ui.dp(4)
            tp.marginEnd = ui.dp(4)
            tiles.addView(tile(a, tvals[i], tlabs[i]), tp)
        }
        root.addView(tiles, ui.lp(14))

        val chart = ui.card()
        chart.addView(ui.tv("آخر 7 أيام", 19f, ui.pal.text, true))
        chart.addView(
            BarsView(
                a, Stats.last(a, 7), Stats.labels(7),
                ui.withAlpha(ui.pal.accent, 120), ui.pal.accent, ui.pal.text, ui.pal.sub, ui.bodyFace
            ),
            ui.lp(8, ui.dp(170))
        )
        chart.addView(
            ui.note("الأسبوع: " + Stats.sum(a, 7) + "   •   الشهر: " + Stats.sum(a, 30)),
            ui.lp(6)
        )
        root.addView(chart, ui.lp(14))

        val quick = ui.card()
        quick.addView(ui.tv("اختصارات سريعة", 19f, ui.pal.text, true))
        ui.addSwitch(
            quick, "إخفاء الدايرة مؤقتاً", "ترجع تظهر من هنا أو من إشعار التطبيق",
            prefs.getBoolean(Keys.PAUSED, false)
        ) { v -> Prefs.setBool(a, Keys.PAUSED, v) }
        ui.addSwitch(
            quick, "التذكير الصوتي", "تشغيل صوتك كل فترة",
            prefs.getBoolean(Keys.R_ON, false)
        ) { v -> Prefs.setBool(a, Keys.R_ON, v) }
        val reset = ui.btn("تصفير العدّاد الحالي", 2)
        reset.setOnClickListener {
            prefs.edit().putInt(Keys.COUNT, 0).apply()
            a.refreshPreviews()
        }
        quick.addView(reset, ui.lp(10, ui.dp(48)))
        root.addView(quick, ui.lp(14))

        return ui.scroll(root)
    }
}
