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
        if (prefs.getBoolean(AK.ON, false)) AdhanService.sync(a)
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
        power.addView(powerIcon, FrameLayout.LayoutParams(ui.dp(40), ui.dp(40), Gravity.CENTER))
        ctl.addView(power, LinearLayout.LayoutParams(ui.dp(88), ui.dp(88)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        val soft = ui.withAlpha(pal.onAccent, 215)
        val hi = ui.tv("عداد الأذكار", 14f, soft, false)
        val status = ui.tv("", 26f, pal.onAccent, true)
        val hint = ui.tv("", 13.5f, soft, false)
        texts.addView(hi)
        texts.addView(status, ui.lp(2))
        texts.addView(hint, ui.lp(2))
        val tpar = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tpar.marginStart = ui.dp(18)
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
            if (OverlayService.instance != null) a.stopOverlay() else a.startOverlay()
            power.postDelayed({ applyState() }, 500)
            power.postDelayed({ applyState() }, 1500)
        }
        a.homeHook = { applyState() }
        root.addView(ctl)

        // ------------------------------------------------ live preview
        val pv = TextView(a)
        pv.gravity = Gravity.CENTER
        val pbox = FrameLayout(a)
        pbox.background = ui.round(pal.preview, 28)
        pbox.addView(pv, FrameLayout.LayoutParams(ui.dp(80), ui.dp(80), Gravity.CENTER))
        a.registerPreview(pv)
        root.addView(pbox, ui.lp(14, ui.dp(170)))

        val items = Counters.list(a)
        if (items.size > 1) {
            val sel = Counters.selected(a)
            val hs = HorizontalScrollView(a)
            hs.isHorizontalScrollBarEnabled = false
            val chips = LinearLayout(a)
            chips.orientation = LinearLayout.HORIZONTAL
            for (ct in items) {
                val on = ct.idx == sel
                val ch = ui.tv(ct.name, 14f, if (on) pal.onAccent else pal.text, false)
                ch.gravity = Gravity.CENTER
                ch.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
                ch.background = ui.round(if (on) pal.accent else pal.chip, 16)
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
            root.addView(hs, ui.lp(12))
        }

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

        // ------------------------------------------------ prayer
        val ah = ui.card()
        val nowMs = System.currentTimeMillis()
        val nx = AdhanSchedule.next(a, nowMs)
        val adhanOn = prefs.getBoolean(AK.ON, false)
        ah.addView(ui.tv("الصلاة القادمة", 19f, pal.text, true))
        ah.addView(
            ui.tv(
                AdhanSchedule.label(a, nx.first, nx.second) + "  " + AdhanSchedule.clock(a, nx.second),
                24f, pal.accent, true
            ),
            ui.lp(6)
        )
        val ahNote = "باقي " + AdhanSchedule.remain(nx.second - nowMs) +
                (if (adhanOn) "" else " • الأذان التلقائي متوقف، اضغط للتفعيل")
        ah.addView(ui.note(ahNote), ui.lp(4))
        ui.ripple(ah)
        ah.setOnClickListener { a.openSub(AdhanPage.build(a)) }
        root.addView(ah, ui.lp(14))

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
