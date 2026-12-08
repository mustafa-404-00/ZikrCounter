package com.zikr.counter

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

object HomePage {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val root = ui.pageRoot()

        root.addView(ui.banner("عداد الأذكار", "«أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ»"))

        val pv = TextView(a)
        pv.gravity = Gravity.CENTER
        val pbox = FrameLayout(a)
        pbox.background = ui.round(ui.pal.preview, 24)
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
        val p2 = LinearLayout.LayoutParams(0, ui.dp(54), 1f)
        row.addView(start, p1)
        row.addView(stop, p2)
        root.addView(row, ui.lp(14))

        root.addView(
            ui.group("اختصارات سريعة", null, true) { b ->
                ui.addSwitch(
                    b, "إخفاء الدايرة مؤقتاً", "ترجع تظهر من هنا أو من إشعار التطبيق",
                    prefs.getBoolean(Keys.PAUSED, false)
                ) { v -> Prefs.setBool(a, Keys.PAUSED, v) }
                ui.addSwitch(
                    b, "التذكير الصوتي", "قراءة الذكر كل فترة",
                    prefs.getBoolean(Keys.R_ON, false)
                ) { v -> Prefs.setBool(a, Keys.R_ON, v) }
                val reset = ui.btn("تصفير العداد", 2)
                reset.setOnClickListener {
                    prefs.edit().putInt(Keys.COUNT, 0).apply()
                    a.refreshPreviews()
                }
                b.addView(reset, ui.lp(12, ui.dp(48)))
            }, ui.lp(14)
        )

        root.addView(
            ui.group("طريقة الاستخدام", "اضغط لقراءتها", false) { b ->
                b.addView(ui.note("• اضغط على الدايرة للعد"), ui.lp(8))
                b.addView(ui.note("• اسحبها لأي مكان، وهتفتكر مكانها"), ui.lp(6))
                b.addView(ui.note("• الضغطة الطويلة بتصفّر أو تفتح قائمة، حسب اختيارك في السلوك"), ui.lp(6))
                b.addView(ui.note("• من إشعار التطبيق تقدر تخفيها أو توقفها"), ui.lp(6))
            }, ui.lp(12)
        )

        return ui.scroll(root)
    }
}
