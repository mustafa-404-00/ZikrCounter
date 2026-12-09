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

        root.addView(ui.hero("عداد الأذكار", "«أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ»"))

        val pv = TextView(a)
        pv.gravity = Gravity.CENTER
        val pbox = FrameLayout(a)
        pbox.background = ui.round(ui.pal.preview, 28)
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

        val quick = ui.card()
        quick.addView(ui.tv("اختصارات سريعة", 19f, ui.pal.text, true))
        ui.addSwitch(
            quick, "إخفاء الدايرة مؤقتاً", "ترجع تظهر من هنا أو من إشعار التطبيق",
            prefs.getBoolean(Keys.PAUSED, false)
        ) { v -> Prefs.setBool(a, Keys.PAUSED, v) }
        ui.addSwitch(
            quick, "التذكير الصوتي", "تشغيل الذكر كل فترة",
            prefs.getBoolean(Keys.R_ON, false)
        ) { v -> Prefs.setBool(a, Keys.R_ON, v) }
        val reset = ui.btn("تصفير العداد", 2)
        reset.setOnClickListener {
            prefs.edit().putInt(Keys.COUNT, 0).apply()
            a.refreshPreviews()
        }
        quick.addView(reset, ui.lp(10, ui.dp(48)))
        root.addView(quick, ui.lp(14))

        val how = ui.card()
        how.addView(ui.tv("طريقة الاستخدام", 19f, ui.pal.text, true))
        how.addView(ui.note("• اضغط على الدايرة للعد"), ui.lp(8))
        how.addView(ui.note("• اسحبها لأي مكان، وهتفتكر مكانها"), ui.lp(6))
        how.addView(ui.note("• ارمِها لتحت لحد علامة ✕ عشان تخفيها زي ماسنجر"), ui.lp(6))
        how.addView(ui.note("• الضغطة الطويلة تصفّر أو تفتح قائمة، حسب اختيارك"), ui.lp(6))
        root.addView(how, ui.lp(14))

        return ui.scroll(root)
    }
}
