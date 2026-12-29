package com.zikr.counter

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

object CirclePage {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("الدايرة", "شكل الدايرة وحركتها وإخفاؤها"))

        val pv = TextView(a)
        pv.gravity = Gravity.CENTER
        val pbox = FrameLayout(a)
        pbox.background = ui.round(ui.pal.preview, 28)
        pbox.addView(pv, FrameLayout.LayoutParams(ui.dp(80), ui.dp(80), Gravity.CENTER))
        a.registerPreview(pv)
        root.addView(pbox, ui.lp(14, ui.dp(190)))

        val swatches = ArrayList<View>()

        fun paintSwatches() {
            val sel = prefs.getInt(Keys.COLOR, 0).coerceIn(0, 9)
            for (i in swatches.indices) {
                val g = GradientDrawable()
                g.shape = GradientDrawable.OVAL
                g.setColor(if (i == Cfg.CLEAR) Color.WHITE else Cfg.colorOf(prefs, i))
                g.setStroke(
                    ui.dp(if (i == sel) 4 else 1),
                    if (i == sel) ui.pal.text else ui.pal.line
                )
                swatches[i].background = g
            }
        }

        fun repaint() {
            a.refreshPreviews()
            paintSwatches()
        }

        fun applyCustomColor(h: Int, v: Int) {
            val col = Color.HSVToColor(floatArrayOf(h.toFloat(), 0.85f, v / 100f))
            prefs.edit()
                .putInt(Keys.CUSTOM_H, h)
                .putInt(Keys.CUSTOM_V, v)
                .putInt(Keys.CUSTOM_COLOR, col)
                .putInt(Keys.COLOR, Cfg.CUSTOM)
                .apply()
            repaint()
        }

        root.addView(
            ui.group(Icons.SHAPE, "الشكل والحجم", "الشكل، الحجم، الشفافية", true) { b ->
                ui.addChoices(
                    b, "شكل الدايرة", listOf("دايرة", "مربع بحواف", "كبسولة"),
                    prefs.getInt(Keys.SHAPE, 0).coerceIn(0, 2)
                ) { i ->
                    Prefs.setInt(a, Keys.SHAPE, i)
                    repaint()
                }
                ui.addSlider(
                    b, "الحجم", 100,
                    (prefs.getInt(Keys.SIZE, 80) - 40).coerceIn(0, 100),
                    { p -> (40 + p).toString() }
                ) { p ->
                    Prefs.setInt(a, Keys.SIZE, 40 + p)
                    repaint()
                }
                ui.addSlider(
                    b, "حجم الرقم", 80,
                    (prefs.getInt(Keys.TEXT_SCALE, 100) - 60).coerceIn(0, 80),
                    { p -> (60 + p).toString() + "%" }
                ) { p ->
                    Prefs.setInt(a, Keys.TEXT_SCALE, 60 + p)
                    repaint()
                }
                ui.addSlider(
                    b, "الشفافية", 80,
                    (prefs.getInt(Keys.ALPHA, 90) - 20).coerceIn(0, 80),
                    { p -> (20 + p).toString() + "%" }
                ) { p ->
                    Prefs.setInt(a, Keys.ALPHA, 20 + p)
                    repaint()
                }
            }, ui.lp(14)
        )

        root.addView(
            ui.group(Icons.DROP, "الألوان", "10 ألوان + لون حر + تدرج", false) { b ->
                val rows = arrayOf(LinearLayout(a), LinearLayout(a))
                for (r in rows) {
                    r.orientation = LinearLayout.HORIZONTAL
                    r.gravity = Gravity.CENTER
                    b.addView(r, ui.lp(10))
                }
                for (i in Cfg.colors.indices) {
                    val sw = TextView(a)
                    sw.gravity = Gravity.CENTER
                    sw.textSize = 10f
                    if (i == Cfg.CLEAR) {
                        sw.text = "شفاف"
                        sw.setTextColor(ui.c("#444444"))
                    }
                    if (i == Cfg.CUSTOM) {
                        sw.text = "حر"
                        sw.setTextColor(Color.WHITE)
                    }
                    sw.setOnClickListener {
                        Prefs.setInt(a, Keys.COLOR, i)
                        repaint()
                    }
                    swatches.add(sw)
                    val p = LinearLayout.LayoutParams(ui.dp(44), ui.dp(44))
                    p.setMargins(ui.dp(5), 0, ui.dp(5), 0)
                    rows[i / 5].addView(sw, p)
                }
                ui.addSlider(
                    b, "درجة اللون الحر", 360,
                    prefs.getInt(Keys.CUSTOM_H, 150).coerceIn(0, 360),
                    { p -> p.toString() + "°" }
                ) { p -> applyCustomColor(p, prefs.getInt(Keys.CUSTOM_V, 80)) }
                ui.addSlider(
                    b, "سطوع اللون الحر", 70,
                    (prefs.getInt(Keys.CUSTOM_V, 80) - 30).coerceIn(0, 70),
                    { p -> (30 + p).toString() + "%" }
                ) { p -> applyCustomColor(prefs.getInt(Keys.CUSTOM_H, 150), 30 + p) }
                ui.addSwitch(
                    b, "تدرج لوني", "من الفاتح للغامق",
                    prefs.getBoolean(Keys.GRADIENT, false)
                ) { v ->
                    Prefs.setBool(a, Keys.GRADIENT, v)
                    repaint()
                }
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.TEXT, "الإطار والخط", "الإطار، خط الرقم، الأرقام العربية", false) { b ->
                ui.addSlider(
                    b, "سُمك الإطار", 8,
                    prefs.getInt(Keys.BORDER_W, 0).coerceIn(0, 8),
                    { p -> if (p == 0) "بدون" else p.toString() }
                ) { p ->
                    Prefs.setInt(a, Keys.BORDER_W, p)
                    repaint()
                }
                val borderIdx = intArrayOf(Cfg.GOLD, Cfg.WHITE, Cfg.DARK, 0)
                var selBorder = 0
                for (i in borderIdx.indices) {
                    if (borderIdx[i] == prefs.getInt(Keys.BORDER_C, Cfg.GOLD)) selBorder = i
                }
                ui.addChoices(
                    b, "لون الإطار", listOf("ذهبي", "أبيض", "داكن", "زمردي"), selBorder
                ) { i ->
                    Prefs.setInt(a, Keys.BORDER_C, borderIdx[i])
                    repaint()
                }
                ui.addChoices(
                    b, "خط الرقم", listOf("عادي", "عريض", "سيريف", "سيريف+", "خط التطبيق"),
                    prefs.getInt(Keys.FONT, 1).coerceIn(0, 4)
                ) { i ->
                    Prefs.setInt(a, Keys.FONT, i)
                    repaint()
                }
                ui.addSwitch(
                    b, "أرقام عربية (١٢٣)", null,
                    prefs.getBoolean(Keys.ARABIC, false)
                ) { v ->
                    Prefs.setBool(a, Keys.ARABIC, v)
                    repaint()
                }
                val labelBtn = ui.btn("", 1)
                fun refreshLabel() {
                    val lab = prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL
                    labelBtn.text = "اسم الذكر على الدايرة: " + lab
                }
                fun setDhikr(text: String, label: String) {
                    prefs.edit().putString(Keys.R_TEXT, text).putString(Keys.LABEL, label).apply()
                    refreshLabel()
                    repaint()
                }
                fun customDhikr() {
                    val box = LinearLayout(a)
                    box.orientation = LinearLayout.VERTICAL
                    box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4))
                    val e1 = EditText(a)
                    e1.hint = "اسم الذكر"
                    e1.setText(prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL))
                    box.addView(e1)
                    ui.dialog()
                        .setTitle("ذكر مخصص")
                        .setView(box)
                        .setPositiveButton("حفظ") { _, _ ->
                            val t = e1.text.toString().trim()
                            if (t.isNotEmpty()) setDhikr(t, t)
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                }
                refreshLabel()
                labelBtn.setOnClickListener {
                    val n = Cfg.dhikrs.size
                    val names = Array(n + 1) { i ->
                        if (i < n) Cfg.dhikrs[i].second else "اسم مخصص…"
                    }
                    ui.dialog()
                        .setTitle("اختار الذكر")
                        .setItems(names) { _, which ->
                            if (which < n) setDhikr(Cfg.dhikrs[which].first, Cfg.dhikrs[which].second)
                            else customDhikr()
                        }
                        .show()
                }
                b.addView(labelBtn, ui.lp(10, ui.dp(48)))
                ui.addSwitch(
                    b, "اسم الذكر تحت الرقم", "يظهر الاسم تحت الرقم على الدايرة",
                    prefs.getBoolean(Keys.SHOW_LABEL, false)
                ) { v ->
                    Prefs.setBool(a, Keys.SHOW_LABEL, v)
                    repaint()
                }
            }, ui.lp(12)
        )

        BehaviorSection.addTo(a, root)

        paintSwatches()
        return ui.scroll(root)
    }
}
