package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout

object GoalsPage {

    private fun askNumber(a: MainActivity, title: String, current: Int, onOk: (Int) -> Unit) {
        val ui = a.ui
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4))
        val e = EditText(a)
        e.inputType = InputType.TYPE_CLASS_NUMBER
        e.hint = "اكتب أي رقم"
        if (current > 0) e.setText(current.toString())
        box.addView(e)
        ui.dialog()
            .setTitle(title)
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val v = e.text.toString().trim().toIntOrNull()
                if (v != null && v >= 0) onOk(v)
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun addDialog(a: MainActivity) {
        val ui = a.ui
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4))
        val e1 = EditText(a)
        e1.hint = "اسم العدّاد"
        val e2 = EditText(a)
        e2.inputType = InputType.TYPE_CLASS_NUMBER
        e2.hint = "الهدف (اكتب أي رقم، أو سيبه فاضي)"
        box.addView(e1)
        box.addView(e2)
        ui.dialog()
            .setTitle("عدّاد جديد")
            .setView(box)
            .setPositiveButton("إضافة") { _, _ ->
                val name = e1.text.toString().trim()
                val g = e2.text.toString().trim().toIntOrNull() ?: 0
                if (name.isNotEmpty()) {
                    val idx = Counters.add(a, name, g)
                    Counters.switchTo(a, idx)
                    a.recreate()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun presetDialog(a: MainActivity) {
        val names = Array(Counters.presets.size) { i ->
            Counters.presets[i].first + "  (" + Counters.presets[i].second + ")"
        }
        a.ui.dialog()
            .setTitle("اختار عدّاد جاهز")
            .setItems(names) { _, which ->
                val pr = Counters.presets[which]
                val idx = Counters.add(a, pr.first, pr.second)
                Counters.switchTo(a, idx)
                a.recreate()
            }
            .show()
    }

    private fun iconBtn(a: MainActivity, spec: String, color: Int, onClick: () -> Unit): View {
        val ui = a.ui
        val box = FrameLayout(a)
        box.background = ui.round(ui.withAlpha(color, 34), 12)
        box.addView(ui.ic(spec, color), FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.CENTER))
        box.setOnClickListener { onClick() }
        ui.ripple(box)
        return box
    }

    private fun counterRow(
        a: MainActivity,
        ct: Counters.Item,
        selected: Boolean,
        canDelete: Boolean
    ): View {
        val ui = a.ui
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = ui.round(
            if (selected) ui.withAlpha(ui.pal.accent, 34) else ui.pal.chip, 16
        )
        row.setPadding(ui.dp(12), ui.dp(10), ui.dp(8), ui.dp(10))

        val mark = FrameLayout(a)
        val mg = GradientDrawable()
        mg.shape = GradientDrawable.OVAL
        if (selected) mg.setColor(ui.pal.accent) else mg.setStroke(ui.dp(2), ui.pal.sub)
        mark.background = mg
        if (selected) {
            mark.addView(
                ui.ic(Icons.CHECK, ui.pal.onAccent),
                FrameLayout.LayoutParams(ui.dp(16), ui.dp(16), Gravity.CENTER)
            )
        }
        row.addView(mark, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))

        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(ui.tv(ct.name, 15f, ui.pal.text, false))
        val goalTxt = if (ct.goal > 0) "الهدف " + ct.goal else "بدون هدف"
        texts.addView(ui.note(goalTxt + " • العد " + ct.count))
        val tp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tp.marginStart = ui.dp(12)
        row.addView(texts, tp)

        if (canDelete) {
            val bp = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40))
            bp.marginStart = ui.dp(6)
            row.addView(
                iconBtn(a, Icons.TRASH, ui.c("#E0443A")) {
                    ui.dialog()
                        .setTitle("حذف العدّاد؟")
                        .setMessage(ct.name)
                        .setPositiveButton("حذف") { _, _ ->
                            Counters.remove(a, ct.idx)
                            a.recreate()
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                }, bp
            )
        }
        row.setOnClickListener {
            Counters.switchTo(a, ct.idx)
            a.recreate()
        }
        return row
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        Counters.ensure(a)
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("الأهداف", "عدّاداتك وهدفك وسلسلتك اليومية"))

        root.addView(
            ui.group(Icons.NOTE, "العدّادات", "كل عدّاد له اسم وهدف وعدّ خاص", true) { b ->
                val items = Counters.list(a)
                val sel = Counters.selected(a)
                for (ct in items) {
                    b.addView(counterRow(a, ct, ct.idx == sel, items.size > 1), ui.lp(10))
                }
                val add = ui.btn("+  عدّاد جديد", 0)
                add.setOnClickListener { addDialog(a) }
                b.addView(add, ui.lp(14, ui.dp(50)))
                val pre = ui.btn("عدّادات جاهزة (سبحان الله، الحمد لله…)", 1)
                pre.setOnClickListener { presetDialog(a) }
                b.addView(pre, ui.lp(8, ui.dp(50)))
            }, ui.lp(14)
        )

        root.addView(
            ui.group(Icons.TARGET, "الهدف", "رقم تحدده انت للعدّاد الحالي", true) { b ->
                val gb = ui.btn("", 1)

                fun refreshGoal() {
                    val g = prefs.getInt(K2.GOAL, 0)
                    gb.text = if (g > 0) "الهدف: " + g else "الهدف: بدون (اضغط لتحديده)"
                }

                refreshGoal()
                gb.setOnClickListener {
                    askNumber(a, "اكتب الهدف", prefs.getInt(K2.GOAL, 0)) { v ->
                        Counters.setGoal(a, v)
                        refreshGoal()
                        a.refreshPreviews()
                    }
                }
                b.addView(gb, ui.lp(6, ui.dp(50)))

                ui.addSwitch(
                    b, "حلقة التقدم حوالين الدايرة", "بتظهر مع الشكل الدايري بس",
                    prefs.getBoolean(K2.RING, true)
                ) { v ->
                    Prefs.setBool(a, K2.RING, v)
                    a.refreshPreviews()
                }
                ui.addSwitch(
                    b, "عدّ تنازلي", "الرقم يعرض الباقي للوصول للهدف",
                    prefs.getBoolean(K2.COUNTDOWN, false)
                ) { v ->
                    Prefs.setBool(a, K2.COUNTDOWN, v)
                    a.refreshPreviews()
                }
                ui.addSwitch(
                    b, "يبدأ من الصفر بعد الهدف", "بعد ما توصل للهدف العدّاد بيتصفّر لوحده",
                    prefs.getBoolean(K2.GOAL_RESET, false)
                ) { v -> Prefs.setBool(a, K2.GOAL_RESET, v) }
                ui.addSwitch(
                    b, "نغمة عند الوصول للهدف", "بالإضافة للاهتزاز",
                    prefs.getBoolean(K2.GOAL_TONE, false)
                ) { v -> Prefs.setBool(a, K2.GOAL_TONE, v) }
                b.addView(ui.note("مرات إكمال الهدف: " + prefs.getInt(K2.ROUNDS, 0)), ui.lp(8))
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.HEART, "التشجيع والتنبيه", "السلسلة ورسائل التشجيع والاهتزاز عند العد", false) { b ->
                ui.addSwitch(
                    b, "تفعيل السلسلة اليومية", "اليوم بيتحسب لما توصل للحد الأدنى",
                    prefs.getBoolean(K2.STREAK_ON, true)
                ) { v -> Prefs.setBool(a, K2.STREAK_ON, v) }

                val mb = ui.btn("", 1)

                fun refreshMin() {
                    mb.text = "الحد الأدنى اليومي: " + prefs.getInt(K2.DAILY_MIN, 33)
                }

                refreshMin()
                mb.setOnClickListener {
                    askNumber(a, "الحد الأدنى اليومي", prefs.getInt(K2.DAILY_MIN, 33)) { v ->
                        Prefs.setInt(a, K2.DAILY_MIN, v)
                        refreshMin()
                    }
                }
                b.addView(mb, ui.lp(8, ui.dp(50)))

                ui.addSwitch(
                    b, "رسائل التشجيع", "عند الوصول للهدف أو إكمال اليوم",
                    prefs.getBoolean(K2.ENC_ON, true)
                ) { v -> Prefs.setBool(a, K2.ENC_ON, v) }

                val st = Stats.streak(a, prefs.getInt(K2.DAILY_MIN, 33))
                b.addView(
                    ui.note("سلسلتك الحالية: " + st + " يوم • أطول سلسلة: " + Stats.best(a)),
                    ui.lp(10)
                )

                ui.addSlider(
                    b, "اهتزاز عند كل عدّة", 80,
                    prefs.getInt(K2.VIB_MS, 30).coerceIn(0, 80),
                    { p -> if (p == 0) "بدون" else p.toString() + " ms" }
                ) { p -> Prefs.setInt(a, K2.VIB_MS, p) }
                ui.addSwitch(
                    b, "صوت نقرة", "لازم أصوات اللمس تكون شغالة في الموبايل",
                    prefs.getBoolean(K2.TAP_SOUND, false)
                ) { v -> Prefs.setBool(a, K2.TAP_SOUND, v) }
            }, ui.lp(12)
        )

        return ui.scroll(root)
    }
}

object ExtraSettings {

    fun addTo(a: MainActivity, root: LinearLayout) {
        val ui = a.ui
        val prefs = a.prefs

        root.addView(
            ui.group(Icons.NOTE, "النسخ الاحتياطي والنظام", "احفظ إعداداتك، التشغيل التلقائي، وإعادة الضبط", false) { b ->
                b.addView(
                    ui.note("الأصوات اللي رفعتها مش بتتحفظ في النسخة، هتضيفها تاني بعد الاسترجاع"),
                    ui.lp(4)
                )
                val brow = LinearLayout(a)
                brow.orientation = LinearLayout.HORIZONTAL
                b.addView(brow, ui.lp(10))
                val ex = ui.btn("حفظ نسخة", 0)
                ex.setOnClickListener { a.exportBackup() }
                val ep = LinearLayout.LayoutParams(0, ui.dp(48), 1f)
                ep.marginEnd = ui.dp(4)
                brow.addView(ex, ep)
                val im = ui.btn("استرجاع نسخة", 1)
                im.setOnClickListener { a.importBackup() }
                val ip = LinearLayout.LayoutParams(0, ui.dp(48), 1f)
                ip.marginStart = ui.dp(4)
                brow.addView(im, ip)

                ui.addSwitch(
                    b, "تشغيل الدايرة بعد إعادة تشغيل الموبايل", null,
                    prefs.getBoolean(K2.BOOT, false)
                ) { v -> Prefs.setBool(a, K2.BOOT, v) }
                val rs = ui.btn("إعادة ضبط كل الإعدادات", 2)
                rs.setOnClickListener {
                    ui.dialog()
                        .setTitle("إعادة الضبط؟")
                        .setMessage("هترجع كل الإعدادات للافتراضي، والإحصائيات هتفضل زي ما هي.")
                        .setPositiveButton("إعادة ضبط") { _, _ ->
                            a.stopOverlay()
                            Prefs.of(a).edit().clear().apply()
                            a.recreate()
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                }
                b.addView(rs, ui.lp(12, ui.dp(50)))
            }, ui.lp(12)
        )

    }
}
