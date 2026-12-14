package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

object AdhkarPage {

    fun build(a: MainActivity): View = Screen(a).view()

    fun summary(a: MainActivity): String {
        val m = AdhkarStore.stat(a, 0)
        val e = AdhkarStore.stat(a, 1)
        return "الصباح " + m.first + "/" + m.second + "  •  المساء " + e.first + "/" + e.second
    }

    private class Screen(val a: MainActivity) {
        val ui = a.ui
        val pal = ui.pal
        var session = if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < 15) 0 else 1

        val list = LinearLayout(a)
        val soft = ui.withAlpha(pal.onAccent, 215)
        val hTitle = ui.tv("", 14f, soft, false)
        val hBig = ui.tv("", 26f, pal.onAccent, true)
        val hMsg = ui.tv("", 13.5f, soft, false)
        val hStreak = ui.tv("", 13.5f, soft, false)
        val hBar = FrameLayout(a)

        fun gc(id: String): Int = AdhkarStore.getC(a, session, id)

        fun view(): View {
            val root = ui.pageRoot()

            val back = ui.btn("رجوع", 1)
            back.setOnClickListener { a.closeSub() }
            root.addView(back, ui.lp(0, ui.dp(50)))

            root.addView(toggle(), ui.lp(14))
            root.addView(head(), ui.lp(14))

            list.orientation = LinearLayout.VERTICAL
            root.addView(list, ui.lp(2))

            val add = ui.btn("➕ إضافة ذكر خاص بيك", 1)
            add.setOnClickListener { AdhkarEditor.show(a, null) { renderList() } }
            root.addView(add, ui.lp(16, ui.dp(50)))

            renderList()
            return ui.scroll(root)
        }

        fun toggle(): LinearLayout {
            val wrap = LinearLayout(a)
            wrap.orientation = LinearLayout.HORIZONTAL
            wrap.background = ui.round(pal.chip, 16)
            wrap.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
            val names = arrayOf("أذكار الصباح", "أذكار المساء")
            val chips = ArrayList<TextView>()
            for (i in 0..1) {
                val ch = ui.tv(names[i], 15f, pal.text, false)
                ch.gravity = Gravity.CENTER
                ch.setPadding(ui.dp(4), ui.dp(11), ui.dp(4), ui.dp(11))
                wrap.addView(ch, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                chips.add(ch)
            }

            fun paint() {
                for (i in 0..1) {
                    val on = i == session
                    chips[i].background = if (on) ui.round(pal.accent, 12) else null
                    chips[i].setTextColor(if (on) pal.onAccent else pal.text)
                }
            }

            paint()
            for (i in 0..1) {
                chips[i].setOnClickListener {
                    session = i
                    paint()
                    renderList()
                }
            }
            return wrap
        }

        fun head(): LinearLayout {
            val box = LinearLayout(a)
            box.orientation = LinearLayout.VERTICAL
            val g = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(pal.accent, pal.accent2)
            )
            g.cornerRadius = ui.dp(28).toFloat()
            box.background = g
            if (!ui.dark) box.elevation = ui.dp(4).toFloat()
            box.setPadding(ui.dp(22), ui.dp(20), ui.dp(22), ui.dp(20))
            box.addView(hTitle)
            box.addView(hBig, ui.lp(2))
            box.addView(hBar, ui.lp(12, ui.dp(10)))
            box.addView(hMsg, ui.lp(10))
            box.addView(hStreak, ui.lp(4))
            return box
        }

        fun refreshHeader() {
            val items = AdhkarStore.itemsFor(a, session)
            var done = 0
            for (d in items) {
                if (gc(d.id) >= d.count) done++
            }
            val total = items.size
            if (total > 0 && done == total) AdhkarStore.markComplete(a, session)
            val ratio = if (total == 0) 0f else done.toFloat() / total
            hTitle.text = if (session == 0) "أذكار الصباح" else "أذكار المساء"
            hBig.text = done.toString() + " من " + total + " ذكر"
            hBar.removeAllViews()
            hBar.addView(
                LineBar(a, ratio, ui.withAlpha(pal.onAccent, 70), pal.onAccent),
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            hMsg.text = AdhkarStore.message(ratio, session)
            val st = AdhkarStore.streak(a, session)
            if (st > 0) {
                hStreak.text = "🔥 " + st + " يوم ورا بعض"
                hStreak.visibility = View.VISIBLE
            } else {
                hStreak.visibility = View.GONE
            }
        }

        fun renderList() {
            AdhkarStore.ensureDay(a, session)
            list.removeAllViews()
            for (d in AdhkarStore.itemsFor(a, session)) addCard(d)
            refreshHeader()
        }

        fun addCard(d: Dhikr) {
            val card = ui.card()

            val top = LinearLayout(a)
            top.orientation = LinearLayout.HORIZONTAL
            top.gravity = Gravity.CENTER_VERTICAL
            top.addView(
                ui.tv(d.title, 17f, pal.text, true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            val badge = ui.tv("", 15f, pal.accent, true)
            top.addView(badge)
            val opt = ui.tv("خيارات", 12.5f, pal.accent, false)
            opt.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5))
            opt.background = ui.round(ui.withAlpha(pal.accent, 38), 12)
            val op = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            op.marginStart = ui.dp(8)
            top.addView(opt, op)
            card.addView(top)

            if (d.text.isNotEmpty() && d.text != d.title) {
                val body = ui.tv(d.text, 17f, pal.text, false)
                body.setLineSpacing(0f, 1.45f)
                card.addView(body, ui.lp(10))
            }

            val barBox = FrameLayout(a)
            card.addView(barBox, ui.lp(12, ui.dp(8)))
            val hint = ui.note("")
            card.addView(hint, ui.lp(8))

            fun paint() {
                val c = gc(d.id)
                val done = c >= d.count
                badge.text = if (done) "✓ تم" else c.toString() + " / " + d.count
                barBox.removeAllViews()
                barBox.addView(
                    LineBar(a, minOf(1f, c.toFloat() / d.count), pal.chip, pal.accent),
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                card.background = if (done) {
                    ui.round(ui.withAlpha(pal.accent, 38), 24)
                } else {
                    ui.round(pal.card, 24)
                }
                hint.text = if (done) "ما شاء الله، تقبّل الله منك" else "اضغط على الكارت للعدّ"
            }

            paint()

            card.setOnClickListener {
                val c = gc(d.id)
                if (c < d.count) {
                    AdhkarStore.setC(a, session, d.id, c + 1)
                    a.skyBurstFrom(card)
                    AdhkarStore.buzz(a, if (c + 1 >= d.count) 3 else 1)
                    paint()
                    refreshHeader()
                }
            }

            opt.setOnClickListener {
                val opts: Array<CharSequence> = if (d.custom) {
                    arrayOf("تراجع عدّة", "تصفير الذكر", "تعديل", "مسح")
                } else {
                    arrayOf("تراجع عدّة", "تصفير الذكر")
                }
                ui.dialog().setTitle(d.title).setItems(opts) { _, w ->
                    when (w) {
                        0 -> {
                            val c = gc(d.id)
                            if (c > 0) AdhkarStore.setC(a, session, d.id, c - 1)
                            paint()
                            refreshHeader()
                        }
                        1 -> {
                            AdhkarStore.setC(a, session, d.id, 0)
                            paint()
                            refreshHeader()
                        }
                        2 -> AdhkarEditor.show(a, d) { renderList() }
                        3 -> AdhkarEditor.confirmDelete(a, d) { renderList() }
                        else -> {
                        }
                    }
                }.show()
            }

            ui.ripple(card)
            list.addView(card, ui.lp(12))
        }
    }
}
