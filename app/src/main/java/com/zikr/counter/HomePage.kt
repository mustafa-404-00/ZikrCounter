package com.zikr.counter

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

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
        if (prefs.getBoolean(AK.ON, false)) AdhanService.sync(a)
        val root = ui.pageRoot()

        root.addView(AdhanHero.build(a))
        root.addView(HomePower.build(a), ui.lp(14))

        // ------------------------------------------------ today
        val min = maxOf(1, prefs.getInt(K2.DAILY_MIN, 33))
        val today = Stats.today(a)
        val tc = ui.card()
        val trow = LinearLayout(a)
        trow.orientation = LinearLayout.HORIZONTAL
        trow.addView(
            ui.tv("وردك النهارده", 19f, pal.text, true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        trow.addView(ui.tv(today.toString() + " / " + min, 19f, pal.accent, true))
        tc.addView(trow)
        tc.addView(LineBar(a, today.toFloat() / min, pal.chip, pal.accent), ui.lp(12, ui.dp(10)))
        val todayNote = if (today >= min) "ما شاء الله، كمّلت وردك 🎉" else "فاضل " + (min - today) + " عدّة وتكمّل وردك"
        tc.addView(ui.note(todayNote), ui.lp(8))
        root.addView(tc, ui.lp(14))

        // ------------------------------------------------ adhkar
        val ad = ui.card()
        ad.orientation = LinearLayout.HORIZONTAL
        ad.gravity = Gravity.CENTER_VERTICAL
        val adTile = FrameLayout(a)
        adTile.background = ui.round(ui.withAlpha(pal.accent, 38), 14)
        adTile.addView(
            ui.ic(Icons.CHECK, pal.accent),
            FrameLayout.LayoutParams(ui.dp(22), ui.dp(22), Gravity.CENTER)
        )
        val adTp = LinearLayout.LayoutParams(ui.dp(44), ui.dp(44))
        adTp.marginEnd = ui.dp(12)
        ad.addView(adTile, adTp)
        val adTexts = LinearLayout(a)
        adTexts.orientation = LinearLayout.VERTICAL
        adTexts.addView(ui.tv("أذكار الصباح والمساء", 19f, pal.text, true))
        adTexts.addView(ui.note(AdhkarPage.summary(a)))
        ad.addView(adTexts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val adArrow = ui.ic(Icons.CHEVRON, pal.sub)
        adArrow.rotation = 90f
        ad.addView(adArrow, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))
        ui.ripple(ad)
        ad.setOnClickListener { a.openSub(AdhkarPage.build(a)) }
        root.addView(ad, ui.lp(14))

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
        val tcols = intArrayOf(pal.accent, pal.gold, pal.text)
        for (i in 0 until 3) {
            val tp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            tp.marginStart = ui.dp(4)
            tp.marginEnd = ui.dp(4)
            tiles.addView(tile(a, tvals[i], tlabs[i], tcols[i]), tp)
        }
        root.addView(tiles, ui.lp(14))

        val more = ui.btn("عرض الإحصائيات الكاملة", 1)
        more.setOnClickListener { a.openSub(StatsPage.build(a)) }
        root.addView(more, ui.lp(12, ui.dp(50)))

        // ------------------------------------------------ quick toggles
        val quick = ui.card()
        quick.addView(ui.tv("اختصارات سريعة", 19f, pal.text, true))
        ui.addSwitch(
            quick, "التذكير الصوتي", "شغّال في الخلفية على حسب جدولك",
            prefs.getBoolean(Keys.R_ON, false)
        ) { v -> a.setReminder(v) }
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
