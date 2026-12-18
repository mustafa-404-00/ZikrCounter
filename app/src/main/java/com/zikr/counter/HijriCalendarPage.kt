package com.zikr.counter

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object HijriCalendarPage {

    // month to (day to occasion name)
    private val occasions: Map<Int, Map<Int, String>> = mapOf(
        1 to mapOf(1 to "رأس السنة الهجرية", 10 to "يوم عاشوراء"),
        3 to mapOf(12 to "المولد النبوي ﷺ"),
        7 to mapOf(27 to "الإسراء والمعراج"),
        8 to mapOf(15 to "ليلة النصف من شعبان"),
        9 to mapOf(1 to "أول رمضان", 27 to "ليلة القدر (تحرّوها في العشر الأواخر)"),
        10 to mapOf(1 to "عيد الفطر"),
        12 to mapOf(
            9 to "يوم عرفة", 10 to "عيد الأضحى",
            11 to "أيام التشريق", 12 to "أيام التشريق", 13 to "أيام التشريق"
        )
    )

    private val weekNames = arrayOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")
    private val gregMonths = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    fun build(a: MainActivity): View {
        val ui = a.ui
        val pal = ui.pal
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("التقويم الهجري", "الشهر الهجري والمناسبات والأيام البيض"))

        val today = Hijri.todayParts(a)
        var year = today[0]
        var month = today[1]

        val card = ui.card()
        root.addView(card, ui.lp(14))
        val occCard = ui.card()
        root.addView(occCard, ui.lp(12))
        var renderOcc: () -> Unit = {}

        fun render() {
            card.removeAllViews()

            // month navigation
            val nav = LinearLayout(a)
            nav.orientation = LinearLayout.HORIZONTAL
            nav.gravity = Gravity.CENTER_VERTICAL
            val prev = ui.btn("‹ السابق", 1)
            val title = ui.tv(Hijri.months[month - 1] + " " + year + " هـ", 21f, pal.text, true)
            title.gravity = Gravity.CENTER
            val next = ui.btn("التالي ›", 1)
            prev.setOnClickListener {
                month--
                if (month < 1) { month = 12; year-- }
                render()
            }
            next.setOnClickListener {
                month++
                if (month > 12) { month = 1; year++ }
                render()
            }
            nav.addView(next, LinearLayout.LayoutParams(0, ui.dp(46), 1f))
            nav.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f))
            nav.addView(prev, LinearLayout.LayoutParams(0, ui.dp(46), 1f))
            card.addView(nav)

            if (year != today[0] || month != today[1]) {
                val back = ui.btn("ارجع للشهر الحالي", 1)
                back.setOnClickListener { year = today[0]; month = today[1]; render() }
                card.addView(back, ui.lp(8, ui.dp(42)))
            }

            // weekday header, week starts Saturday
            val head = LinearLayout(a)
            head.orientation = LinearLayout.HORIZONTAL
            for (k in 6 downTo 0) {
                val t = ui.tv(weekNames[k], 11.5f, pal.sub, true)
                t.gravity = Gravity.CENTER
                head.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
            card.addView(head, ui.lp(14))

            val len = Hijri.monthLength(year, month)
            val firstJdn = Hijri.hijriJdn(year, month, 1)
            // column of day 1 in a Saturday-first week
            val lead = (Hijri.weekday(firstJdn) + 1) % 7
            val occ = occasions[month] ?: emptyMap()
            var day = 1
            var firstRow = true
            while (day <= len) {
                val row = LinearLayout(a)
                row.orientation = LinearLayout.HORIZONTAL
                // RTL: first added is rightmost = Saturday column
                for (col in 0..6) {
                    val cell = LinearLayout(a)
                    cell.orientation = LinearLayout.VERTICAL
                    cell.gravity = Gravity.CENTER
                    cell.setPadding(0, ui.dp(7), 0, ui.dp(7))
                    val d = if (firstRow && col < lead) 0 else day
                    if (d in 1..len) {
                        val isToday = year == today[0] && month == today[1] && d == today[2]
                        val isOcc = occ.containsKey(d)
                        val isWhite = d in 13..15
                        val num = ui.tv(
                            d.toString(), 16f,
                            when {
                                isToday -> pal.onAccent
                                isOcc -> pal.gold
                                month == 9 -> pal.accent
                                else -> pal.text
                            },
                            isToday || isOcc
                        )
                        num.gravity = Gravity.CENTER
                        cell.addView(num)
                        val dot = ui.tv(
                            when {
                                isOcc -> "●"
                                isWhite -> "○"
                                else -> " "
                            }, 9f, if (isToday) pal.onAccent else pal.gold, false
                        )
                        dot.gravity = Gravity.CENTER
                        cell.addView(dot)
                        cell.background = when {
                            isToday -> ui.round(pal.accent, 14)
                            isOcc -> ui.round(ui.withAlpha(pal.gold, 34), 14)
                            month == 9 -> ui.round(ui.withAlpha(pal.accent, 22), 14)
                            isWhite -> ui.round(ui.withAlpha(pal.accent, 16), 14)
                            else -> null
                        }
                        day++
                    }
                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    lp.marginStart = ui.dp(2)
                    lp.marginEnd = ui.dp(2)
                    lp.topMargin = ui.dp(3)
                    row.addView(cell, lp)
                }
                firstRow = false
                card.addView(row)
            }

            val legend = ui.note("● مناسبة   ○ الأيام البيض (13 و14 و15)   واليوم الحالي مظلّل")
            legend.gravity = Gravity.CENTER
            card.addView(legend, ui.lp(12))
            renderOcc()
        }

        renderOcc = {
            occCard.removeAllViews()
            occCard.addView(ui.tv("مناسبات " + Hijri.months[month - 1], 18f, pal.text, true))
            val occ = occasions[month]
            if (occ.isNullOrEmpty()) {
                occCard.addView(ui.note("مفيش مناسبات معروفة في الشهر ده، والأيام البيض 13 و14 و15 مستحب صيامها."), ui.lp(6))
            } else {
                for ((d, name) in occ.toSortedMap()) {
                    val g = Hijri.gregorian(Hijri.hijriJdn(year, month, d))
                    val row = LinearLayout(a)
                    row.orientation = LinearLayout.HORIZONTAL
                    row.gravity = Gravity.CENTER_VERTICAL
                    val nm = ui.tv(name, 15f, pal.text, false)
                    val np = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    row.addView(nm, np)
                    row.addView(
                        ui.tv(
                            d.toString() + " " + Hijri.months[month - 1] + " • " +
                                g[2] + " " + gregMonths[g[1] - 1] + " " + g[0],
                            13f, pal.gold, true
                        )
                    )
                    occCard.addView(row, ui.lp(10))
                }
            }
            occCard.addView(
                ui.note("التواريخ بالحساب الفلكي وممكن تختلف يوم حسب رؤية الهلال؛ تقدر تظبطها من إعدادات الأذان."),
                ui.lp(12)
            )
        }
        render()

        return ui.scroll(root)
    }
}
