package com.zikr.counter

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

object HomePage {

    private fun tile(a: MainActivity, num: String, label: String, col: Int): View {
        val ui = a.ui
        val t = ui.homeCard()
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
        if (prefs.getBoolean(AK.ON, false)) AdhanService.sync(a)
        val root = ui.pageRoot()

        root.addView(AdhanHero.build(a))
        val cal = ui.btn("التقويم الهجري والمناسبات", 1)
        cal.background = ui.round(pal.card, 28)
        cal.setTextColor(pal.accent)
        cal.setOnClickListener { a.openSub(HijriCalendarPage.build(a)) }
        root.addView(cal, ui.lp(12, ui.dp(50)))
        root.addView(HomePower.build(a), ui.lp(14))
        root.addView(HomeWird.build(a), ui.lp(14))
        root.addView(HomeAdhkar.build(a), ui.lp(14))

        // ------------------------------------------------ streak
        val sc = StatsPage.streakCard(a)
        sc.setOnClickListener { a.openSub(StatsPage.build(a)) }
        root.addView(sc, ui.lp(14))

        // ------------------------------------------------ numbers
        val tiles = LinearLayout(a)
        tiles.orientation = LinearLayout.HORIZONTAL
        val tvals = arrayOf(
            Stats.sum(a, 7).toString(), Stats.sum(a, 30).toString(), Stats.total(a).toString()
        )
        val tlabs = arrayOf("آخر 7 أيام", "آخر 30 يوم", "الإجمالي")
        val tcols = intArrayOf(pal.accent, pal.accent, pal.accent)
        for (i in 0 until 3) {
            val tp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            tp.marginStart = ui.dp(4)
            tp.marginEnd = ui.dp(4)
            tiles.addView(tile(a, tvals[i], tlabs[i], tcols[i]), tp)
        }
        root.addView(tiles, ui.lp(14))

        val more = ui.btn("عرض الإحصائيات الكاملة", 1)
        more.background = ui.round(pal.card, 28)
        more.setTextColor(pal.accent)
        more.setOnClickListener { a.openSub(StatsPage.build(a)) }
        root.addView(more, ui.lp(12, ui.dp(50)))

        // ------------------------------------------------ quick toggles
        val quick = ui.homeCard()
        quick.addView(ui.tv("اختصارات سريعة", 19f, pal.text, true))
        quick.addView(ui.note("الذكر الصوتي: دوس الأيقونة الثابتة تحت على الشمال — دوسة تشغّل ودوسة تقفل."))
        ui.addSwitch(
            quick, "وضع كبار السن", "خط أكبر وأزرار أوضح",
            prefs.getBoolean("elderly", false)
        ) { v ->
            Prefs.setBool(a, "elderly", v)
            a.recreate()
        }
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
