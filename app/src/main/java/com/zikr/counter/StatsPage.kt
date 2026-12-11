package com.zikr.counter

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import java.util.Calendar

object StatsPage {

    private fun dayNums(n: Int): Array<String> = Array(n) { i ->
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(n - 1 - i))
        cal.get(Calendar.DAY_OF_MONTH).toString()
    }

    private fun streakMsg(st: Int, min: Int): String {
        if (st <= 0) return "ابدأ سلسلتك النهارده بـ " + min + " عدّة"
        if (st == 1) return "بداية موفقة! كمّل بكرة"
        if (st < 5) return "ثبات جميل، لا تقطعها"
        if (st < 10) return "ما شاء الله، أسبوع بيقرب"
        if (st < 30) return "التزام رائع، ثبّتك الله"
        return "ما شاء الله! التزام الأبطال"
    }

    fun streakCard(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val rawMin = prefs.getInt(K2.DAILY_MIN, 33)
        val min = maxOf(1, rawMin)
        val st = Stats.streak(a, rawMin)
        val best = Stats.best(a)
        val today = Stats.today(a)

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val warm = if (ui.dark) {
            intArrayOf(ui.c("#B45309"), ui.c("#9A3412"))
        } else {
            intArrayOf(ui.c("#F59E0B"), ui.c("#EA580C"))
        }
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, warm)
        g.cornerRadius = ui.dp(28).toFloat()
        box.background = g
        if (!ui.dark) box.elevation = ui.dp(3).toFloat()
        box.setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(18))

        val top = LinearLayout(a)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.addView(ui.ic(Icons2.FLAME, ui.c("#FFF3C4")), LinearLayout.LayoutParams(ui.dp(58), ui.dp(58)))
        val num = ui.tv(st.toString(), 50f, Color.WHITE, true)
        val np = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        np.marginStart = ui.dp(12)
        top.addView(num, np)
        val side = LinearLayout(a)
        side.orientation = LinearLayout.VERTICAL
        side.addView(ui.tv("يوم متواصل", 18f, Color.WHITE, true))
        side.addView(ui.tv(streakMsg(st, min), 13f, Color.argb(235, 255, 255, 255), false))
        val sp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        sp.marginStart = ui.dp(12)
        top.addView(side, sp)
        box.addView(top)

        val status = if (today >= min) "✅ كمّلت وردك النهارده" else "فاضل " + (min - today) + " عدّة النهارده"
        box.addView(ui.tv(status, 14.5f, Color.WHITE, false), ui.lp(12))

        val done = BooleanArray(7) { i -> Stats.day(a, 6 - i) >= min }
        val strip = WeekStrip(
            a, done, Stats.labels(7), Color.WHITE, Color.argb(70, 255, 255, 255),
            Color.WHITE, Color.WHITE, ui.c("#EA580C"), ui.bodyFace
        )
        box.addView(strip, ui.lp(12, ui.dp(72)))

        val ms = intArrayOf(3, 7, 14, 30, 60, 100, 200, 365)
        var next = ms[ms.size - 1]
        for (m in ms) {
            if (m > st) {
                next = m
                break
            }
        }
        val frac = if (st >= next) 1f else st.toFloat() / next
        box.addView(
            LineBar(a, frac, Color.argb(80, 255, 255, 255), Color.WHITE),
            ui.lp(6, ui.dp(10))
        )
        val left = if (next > st) next - st else 0
        box.addView(
            ui.tv(
                "الهدف التالي: " + next + " يوم  (باقي " + left + ")   •   أطول سلسلة: " + best,
                12.5f, Color.argb(235, 255, 255, 255), false
            ),
            ui.lp(8)
        )
        return box
    }

    private fun tile(a: MainActivity, num: String, label: String, col: Int): View {
        val ui = a.ui
        val t = ui.card()
        t.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
        t.addView(ui.tv(num, 28f, col, true))
        t.addView(ui.note(label))
        return t
    }

    private fun row(a: MainActivity, label: String, value: String): View {
        val ui = a.ui
        val r = LinearLayout(a)
        r.orientation = LinearLayout.HORIZONTAL
        r.setPadding(0, ui.dp(8), 0, ui.dp(8))
        r.addView(
            ui.tv(label, 15f, ui.pal.text, false),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        r.addView(ui.tv(value, 16f, ui.pal.accent, true))
        return r
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val pal = ui.pal
        val prefs = a.prefs
        val min = prefs.getInt(K2.DAILY_MIN, 33)
        val root = ui.pageRoot()

        val header = LinearLayout(a)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val back = FrameLayout(a)
        back.background = ui.round(pal.chip, 16)
        back.addView(
            ui.ic(Icons2.BACK, pal.text),
            FrameLayout.LayoutParams(ui.dp(22), ui.dp(22), Gravity.CENTER)
        )
        back.setOnClickListener { a.closeSub() }
        ui.ripple(back)
        header.addView(back, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
        val tp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tp.marginStart = ui.dp(12)
        header.addView(ui.pageTitle("الإحصائيات", "تقدّمك يوم بيوم"), tp)
        root.addView(header)

        root.addView(streakCard(a), ui.lp(16))

        val g1 = LinearLayout(a)
        g1.orientation = LinearLayout.HORIZONTAL
        val g2 = LinearLayout(a)
        g2.orientation = LinearLayout.HORIZONTAL
        val vals = arrayOf(
            Stats.today(a).toString(), Stats.sum(a, 7).toString(),
            Stats.sum(a, 30).toString(), Stats.total(a).toString()
        )
        val labs = arrayOf("اليوم", "آخر 7 أيام", "آخر 30 يوم", "الإجمالي")
        val cols = intArrayOf(pal.accent, pal.gold, pal.accent2, pal.text)
        for (i in 0 until 4) {
            val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            p.marginStart = ui.dp(4)
            p.marginEnd = ui.dp(4)
            (if (i < 2) g1 else g2).addView(tile(a, vals[i], labs[i], cols[i]), p)
        }
        root.addView(g1, ui.lp(14))
        root.addView(g2, ui.lp(8))

        val chartCard = ui.card()
        chartCard.addView(ui.tv("النشاط", 19f, pal.text, true))
        val holder = FrameLayout(a)

        fun loadChart(range: Int) {
            holder.removeAllViews()
            val n = if (range == 0) 7 else 30
            val labels = if (n == 7) Stats.labels(7) else dayNums(30)
            holder.addView(
                Bars2View(
                    a, Stats.last(a, n), labels,
                    ui.withAlpha(pal.accent, 150), ui.withAlpha(pal.accent, 70), pal.accent,
                    pal.text, pal.sub, pal.line, ui.bodyFace, min,
                    if (n == 7) 1 else 5
                ),
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        ui.addChoices(chartCard, "الفترة", listOf("7 أيام", "30 يوم"), 0) { i -> loadChart(i) }
        chartCard.addView(holder, ui.lp(8, ui.dp(200)))
        chartCard.addView(ui.note("الخط المتقطع = حدك اليومي (" + min + ")"), ui.lp(6))
        loadChart(0)
        root.addView(chartCard, ui.lp(14))

        val heat = ui.card()
        heat.addView(ui.tv("خريطة آخر 5 أسابيع", 19f, pal.text, true))
        heat.addView(ui.note("كل مربع يوم، وكل ما كان أغمق كل ما عدّيت أكتر"), ui.lp(2))
        heat.addView(
            HeatView(a, Stats.last(a, 35), dayNums(35), pal.chip, pal.accent, pal.gold, pal.sub, ui.bodyFace),
            ui.lp(12)
        )
        root.addView(heat, ui.lp(14))

        val l30 = Stats.last(a, 30)
        var sum = 0
        var bestDay = 0
        var active = 0
        for (v in l30) {
            sum += v
            if (v > bestDay) bestDay = v
            if (v > 0) active++
        }
        val ins = ui.card()
        ins.addView(ui.tv("ملخص آخر 30 يوم", 19f, pal.text, true))
        ins.addView(row(a, "المتوسط اليومي", (sum / 30).toString()), ui.lp(6))
        ins.addView(row(a, "المتوسط في الأيام النشطة", (if (active > 0) sum / active else 0).toString()))
        ins.addView(row(a, "أفضل يوم", bestDay.toString()))
        ins.addView(row(a, "الأيام النشطة", active.toString() + " من 30"))
        root.addView(ins, ui.lp(14))

        return ui.scroll(root)
    }
}
