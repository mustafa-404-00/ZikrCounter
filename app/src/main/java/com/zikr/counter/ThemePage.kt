package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object SettingsPage {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("الإعدادات", "المظهر، الخط، وعن التطبيق"))

        root.addView(
            ui.group(Icons.DROP, "المظهر", "الثيم ووضع الشاشة", true) { b ->
                ui.addChoices(
                    b, "وضع الشاشة", listOf("تلقائي", "فاتح", "داكن", "أسود"),
                    prefs.getInt(Keys.MODE, 0).coerceIn(0, 3)
                ) { i ->
                    Prefs.setInt(a, Keys.MODE, i)
                    a.recreate()
                }
                b.addView(ui.tv("الثيم", 15.5f, ui.pal.text, false), ui.lp(16))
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
            ui.group(Icons.TEXT, "الخط", "بيتحمّل من النت أول مرة", false) { b ->
                val names = ArrayList<String>()
                names.add("Tajawal")
                names.add("Almarai")
                names.add("Amiri")
                names.add("Ruqaa")
                names.add("النظام")
                ui.addChoices(
                    b, "خط التطبيق", names,
                    prefs.getInt(Keys.UI_FONT, 0).coerceIn(0, 4)
                ) { i ->
                    Prefs.setInt(a, Keys.UI_FONT, i)
                    if (i >= Fonts.pairs.size || Fonts.isReady(a, i)) {
                        a.recreate()
                    } else {
                        Toast.makeText(a, "جاري تحميل الخط…", Toast.LENGTH_SHORT).show()
                        Fonts.download(a, i) { ok ->
                            a.runOnUiThread {
                                if (ok) {
                                    a.recreate()
                                } else {
                                    Toast.makeText(
                                        a, "مقدرتش أحمّل الخط، اتأكد من النت",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }
                }
                b.addView(
                    ui.note("لو اخترت ملف خط من موبايلك بيتطبق على كل التطبيق"),
                    ui.lp(12)
                )
                val pick = ui.btn("اختيار ملف خط (TTF أو OTF)", 1)
                pick.setOnClickListener { a.pickFile(102, "*/*") }
                b.addView(pick, ui.lp(8, ui.dp(48)))
                val reset = ui.btn("إلغاء الخط المخصص", 1)
                reset.setOnClickListener {
                    Fonts.uiFile(a).delete()
                    a.recreate()
                }
                b.addView(reset, ui.lp(8, ui.dp(48)))
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.INFO, "عن التطبيق", null, true) { b ->
                val ver = try {
                    a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "1.0"
                } catch (e: Exception) {
                    "1.0"
                }
                b.addView(ui.tv("عداد الأذكار", 24f, ui.pal.text, true), ui.lp(4))
                b.addView(ui.note("الإصدار " + ver), ui.lp(2))
                b.addView(
                    ui.tv(
                        "دايرة عايمة تفضل فوق أي تطبيق وتعدّلك أذكارك بضغطة، مع تذكير صوتي بملفاتك أنت، وتخصيص كامل للشكل والسلوك والإخفاء التلقائي.",
                        14.5f, ui.pal.text, false
                    ),
                    ui.lp(12)
                )

                val dev = LinearLayout(a)
                dev.orientation = LinearLayout.VERTICAL
                dev.background = ui.round(ui.withAlpha(ui.pal.accent, 30), 20)
                dev.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
                dev.addView(ui.note("تصميم وتطوير"))
                dev.addView(ui.tv("Mustafa Mahmoud", 24f, ui.pal.accent, true), ui.lp(2))
                b.addView(dev, ui.lp(16))

                val dua = LinearLayout(a)
                dua.orientation = LinearLayout.HORIZONTAL
                dua.gravity = Gravity.CENTER_VERTICAL
                dua.background = ui.round(ui.pal.chip, 20)
                dua.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
                val heart = ui.ic(Icons.HEART, ui.pal.accent)
                val hp = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
                hp.marginEnd = ui.dp(12)
                dua.addView(heart, hp)
                dua.addView(
                    ui.tv(
                        "المصمم يتمنى لكم الدعاء، فلا تنسوه من صالح دعائكم، وجزاكم الله خيراً",
                        14.5f, ui.pal.text, false
                    ),
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                )
                b.addView(dua, ui.lp(10))
            }, ui.lp(12)
        )

        ExtraSettings.addTo(a, root)

        return ui.scroll(root)
    }

    private fun themeCard(a: MainActivity, i: Int, selected: Boolean): View {
        val ui = a.ui
        val pal = Themes.build(i, ui.dark, ui.black)

        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER
        val bg = GradientDrawable()
        bg.setColor(pal.bg)
        bg.cornerRadius = ui.dp(18).toFloat()
        bg.setStroke(ui.dp(if (selected) 3 else 1), if (selected) pal.accent else pal.line)
        card.background = bg
        card.setPadding(ui.dp(10), ui.dp(14), ui.dp(10), ui.dp(14))

        val dot = TextView(a)
        dot.text = if (selected) "✓" else ""
        dot.gravity = Gravity.CENTER
        dot.setTextColor(pal.onAccent)
        dot.textSize = 18f
        val dg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, pal.accent2)
        )
        dg.shape = GradientDrawable.OVAL
        dot.background = dg
        card.addView(dot, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))

        val name = ui.tv(Themes.fams[i].name, 15f, pal.text, true)
        name.gravity = Gravity.CENTER
        card.addView(name, ui.lp(8))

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
