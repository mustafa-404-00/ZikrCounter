package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object ThemePage {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("المظهر", "لون التطبيق، الوضع، والخط"))

        root.addView(
            ui.group("ألوان التطبيق", "اضغط على أي ثيم يتطبق فوراً", true) { b ->
                val cur = prefs.getInt(Keys.THEME, 0)
                var row: LinearLayout? = null
                for (i in Themes.fams.indices) {
                    if (i % 2 == 0) {
                        val r = LinearLayout(a)
                        r.orientation = LinearLayout.HORIZONTAL
                        b.addView(r, ui.lp(10))
                        row = r
                    }
                    val card = themeCard(a, i, i == cur)
                    val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    p.marginStart = ui.dp(5)
                    p.marginEnd = ui.dp(5)
                    row?.addView(card, p)
                }
            }, ui.lp(14)
        )

        root.addView(
            ui.group("وضع الشاشة", "فاتح، داكن، أو تلقائي مع الموبايل", true) { b ->
                ui.addChoices(
                    b, "الوضع", listOf("تلقائي", "فاتح", "داكن"),
                    prefs.getInt(Keys.MODE, 0).coerceIn(0, 2)
                ) { i ->
                    Prefs.setInt(a, Keys.MODE, i)
                    a.recreate()
                }
            }, ui.lp(12)
        )

        root.addView(
            ui.group("الخط", "اختار خط من الموبايل لو حابب", false) { b ->
                ui.addChoices(
                    b, "نمط العناوين", listOf("نسخ مزخرف", "عصري عريض"),
                    prefs.getInt(Keys.UI_FONT, 0).coerceIn(0, 1)
                ) { i ->
                    Prefs.setInt(a, Keys.UI_FONT, i)
                    a.recreate()
                }
                b.addView(
                    ui.note("لو اخترت خط من الموبايل بيتطبق على كل التطبيق ويلغي النمط ده"),
                    ui.lp(10)
                )
                val pick = ui.btn("اختيار ملف خط (TTF أو OTF)", 0)
                pick.setOnClickListener { a.pickFile(102, "*/*") }
                b.addView(pick, ui.lp(10, ui.dp(48)))
                val reset = ui.btn("رجوع للخط الافتراضي", 1)
                reset.setOnClickListener {
                    Fonts.uiFile(a).delete()
                    a.recreate()
                }
                b.addView(reset, ui.lp(8, ui.dp(48)))
            }, ui.lp(12)
        )

        return ui.scroll(root)
    }

    private fun themeCard(a: MainActivity, i: Int, selected: Boolean): View {
        val ui = a.ui
        val pal = Themes.build(i, ui.dark)

        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER
        val bg = GradientDrawable()
        bg.setColor(pal.bg)
        bg.cornerRadius = ui.dp(16).toFloat()
        bg.setStroke(ui.dp(if (selected) 3 else 1), if (selected) pal.accent else pal.line)
        card.background = bg
        card.setPadding(ui.dp(10), ui.dp(14), ui.dp(10), ui.dp(14))

        val dot = TextView(a)
        dot.text = if (selected) "✓" else ""
        dot.gravity = Gravity.CENTER
        dot.setTextColor(pal.onAccent)
        dot.textSize = 18f
        val dg = GradientDrawable()
        dg.shape = GradientDrawable.OVAL
        dg.setColor(pal.accent)
        dot.background = dg
        card.addView(dot, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))

        val name = ui.tv(Themes.fams[i].name, 16f, pal.text, true)
        name.gravity = Gravity.CENTER
        card.addView(name, ui.lp(8))

        val strip = LinearLayout(a)
        strip.orientation = LinearLayout.HORIZONTAL
        strip.gravity = Gravity.CENTER
        val cols = intArrayOf(pal.card, pal.gold, pal.preview)
        for (k in cols.indices) {
            val s = View(a)
            val sg = GradientDrawable()
            sg.shape = GradientDrawable.OVAL
            sg.setColor(cols[k])
            sg.setStroke(ui.dp(1), pal.line)
            s.background = sg
            val sp = LinearLayout.LayoutParams(ui.dp(14), ui.dp(14))
            sp.setMargins(ui.dp(3), 0, ui.dp(3), 0)
            strip.addView(s, sp)
        }
        card.addView(strip, ui.lp(8))

        card.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start()
            } else if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
            false
        }
        card.setOnClickListener {
            Prefs.setInt(a, Keys.THEME, i)
            a.recreate()
        }
        return card
    }
}
