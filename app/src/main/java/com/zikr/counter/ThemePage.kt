package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object SettingsPage {

    private fun feature(a: MainActivity, spec: String, text: String): View {
        val ui = a.ui
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val tile = FrameLayout(a)
        tile.background = ui.round(ui.withAlpha(ui.pal.accent, 34), 12)
        tile.addView(
            ui.ic(spec, ui.pal.accent),
            FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.CENTER)
        )
        row.addView(tile, LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)))
        val tp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tp.marginStart = ui.dp(12)
        row.addView(ui.tv(text, 14.5f, ui.pal.text, false), tp)
        return row
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("الإعدادات", "المظهر، الخط، النسخ الاحتياطي، وعن التطبيق"))

        root.addView(
            ui.group(Icons.EYE, "وضع كبار السن", "خط أكبر وأزرار أوضح وإعدادات أبسط", true) { b ->
                ui.addSwitch(
                    b, "تشغيل وضع كبار السن",
                    "بيكبّر الخط والأزرار ويطوي الإعدادات المتقدمة، ويرجع كل حاجة زي ما كانت لما تقفله",
                    prefs.getBoolean("elderly", false)
                ) { v ->
                    Prefs.setBool(a, "elderly", v)
                    a.recreate()
                }
            }, ui.lp(14)
        )

        root.addView(
            ui.group(null, "رفيق يقين", "مساعد صغير فوق في النص يشجعك، من غير نت", true) { b ->
                ui.addSwitch(
                    b, "تشغيل الرفيق",
                    "إيقافه بيرجع التطبيق زي ما كان بالظبط، وبياناته منفصلة عن بياناتك",
                    CompanionPrefs.enabled(a)
                ) { v ->
                    CompanionPrefs.setEnabled(a, v)
                    a.companionRebuild()
                }
                ui.addSwitch(
                    b, "أصوات الرفيق",
                    "مؤثرات خفيفة لظهور كلامه والاحتفال والتنبيه قبل الفرض، وبتسكت مع الصامت ووقت الصلاة",
                    CompanionPrefs.soundEnabled(a)
                ) { v -> CompanionPrefs.setSoundEnabled(a, v) }
                ui.addSwitch(
                    b, "تجول الرفيق",
                    "يتحرك حواليك أثناء تصفح التطبيق ويطلع من الجوانب، أو اقفله عشان يثبت فوق في النص",
                    CompanionPrefs.roamEnabled(a)
                ) { v ->
                    CompanionPrefs.setRoamEnabled(a, v)
                    a.companionRebuild()
                }
                val pick = ui.btn("اختار رفيقك واسمه وطبعه", 1)
                pick.setOnClickListener { a.openSub(CompanionPage.build(a)) }
                b.addView(pick, ui.lp(10))
                val mute = ui.btn("اسكت الرفيق النهارده", 1)
                mute.setOnClickListener {
                    CompanionPrefs.muteToday(a)
                    android.widget.Toast.makeText(a, "الرفيق هيسكت لآخر النهارده",
                        android.widget.Toast.LENGTH_SHORT).show()
                }
                b.addView(mute, ui.lp(8))
                val clear = ui.btn("امسح ذاكرة الرفيق المتعلمة", 2)
                clear.setOnClickListener {
                    CompanionPrefs.clearMemory(a)
                    a.companionRefresh()
                    android.widget.Toast.makeText(a,
                        "ذاكرة الرفيق اتمسحت، وبيانات التطبيق زي ما هي",
                        android.widget.Toast.LENGTH_LONG).show()
                }
                b.addView(clear, ui.lp(8))
            }, ui.lp(14)
        )

        root.addView(
            ui.group(Icons.DROP, "المظهر", "الثيم ووضع الشاشة", true) { b ->
                ui.addChoices(
                    b, "وضع الشاشة", listOf("تلقائي", "فاتح", "داكن", "أسود"),
                    prefs.getInt(Keys.MODE, 0).coerceIn(0, 3)
                ) { i ->
                    Prefs.setInt(a, Keys.MODE, i)
                    a.recreate()
                }
                ui.addChoices(
                    b, "الثيمات الحية", listOf("بدون", "سماء الصلاة 🌙"),
                    prefs.getInt(Keys.LIVING, 0).coerceIn(0, 1)
                ) { i ->
                    Prefs.setInt(a, Keys.LIVING, i)
                    a.recreate()
                }
                b.addView(
                    ui.note(
                        "سماء الصلاة: خلفية التطبيق سماء حية بتتغير مع مواقيت الصلاة، " +
                            "وموضع الشمس أو القمر على القوس بيوريك تقدمك للصلاة الجاية، " +
                            "وكل عدّة بتطلع نجوم دهبية. ألوان الثيم تحت بتشتغل لما الثيم الحي مقفول."
                    ), ui.lp(8)
                )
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

        ExtraSettings.addTo(a, root)

        root.addView(
            ui.group(Icons.INFO, "عن التطبيق", null, true) { b ->
                val ver = try {
                    a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "1.0"
                } catch (e: Exception) {
                    "1.0"
                }
                // header: icon tile + name + version
                val head = LinearLayout(a)
                head.orientation = LinearLayout.HORIZONTAL
                head.gravity = Gravity.CENTER_VERTICAL
                val tile = FrameLayout(a)
                val tg = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(ui.pal.accent, ui.pal.accent2)
                )
                tg.cornerRadius = ui.dp(18).toFloat()
                tile.background = tg
                tile.addView(
                    ui.ic(Icons2.MOON, ui.pal.onAccent),
                    FrameLayout.LayoutParams(ui.dp(30), ui.dp(30), Gravity.CENTER)
                )
                head.addView(tile, LinearLayout.LayoutParams(ui.dp(58), ui.dp(58)))
                val titles = LinearLayout(a)
                titles.orientation = LinearLayout.VERTICAL
                val tp = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
                tp.marginStart = ui.dp(14)
                titles.addView(ui.tv("يقين", 30f, ui.pal.text, true))
                titles.addView(ui.note("رفيقك اليومي للذكر والصلاة"))
                head.addView(titles, tp)
                val verChip = ui.tv("الإصدار " + ver, 12.5f, ui.pal.accent, true)
                verChip.background = ui.round(ui.withAlpha(ui.pal.accent, 30), 999)
                verChip.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6))
                head.addView(verChip)
                b.addView(head, ui.lp(6))

                b.addView(
                    ui.tv(
                        "يقين يجمع لك مواقيت الصلاة والأذان، وأذكار الصباح والمساء، " +
                            "ودايرة عدّ عائمة أنيقة تظهر فوق تطبيقاتك وتحسب أذكارك بلمسة واحدة، " +
                            "مع أهداف وسلسلة يومية وإحصائيات تحفّزك على المداومة، وتذكير صوتي بملفاتك الخاصة. " +
                            "وكل ده بثيمات حية بتتفاعل مع وقتك وذكرك، ومن غير إعلانات أو تتبّع: بياناتك على جهازك وبس.",
                        14.5f, ui.pal.text, false
                    ),
                    ui.lp(14)
                )

                b.addView(feature(a, Icons2.MOON, "مواقيت صلاة وأذان وتاريخ هجري"), ui.lp(16))
                b.addView(feature(a, Icons.WAVE, "أذكار صباح ومساء وأذكار تضيفها بنفسك"), ui.lp(10))
                b.addView(feature(a, Icons.TARGET, "دايرة عائمة قابلة للتخصيص بالكامل"), ui.lp(10))
                b.addView(feature(a, Icons2.FLAME, "أهداف وسلسلة يومية وإحصائيات تفصيلية"), ui.lp(10))
                b.addView(feature(a, Icons.DROP, "ثيمات حية، أولها سماء الصلاة"), ui.lp(10))
                b.addView(feature(a, Icons.EYE, "خصوصية كاملة: لا إعلانات ولا تتبّع"), ui.lp(10))

                val dev = LinearLayout(a)
                dev.orientation = LinearLayout.VERTICAL
                dev.background = ui.round(ui.withAlpha(ui.pal.accent, 30), 20)
                dev.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
                dev.addView(ui.note("تصميم وتطوير"))
                dev.addView(ui.tv("Mustafa Mahmoud", 24f, ui.pal.accent, true), ui.lp(2))
                dev.addView(
                    ui.note("طُوّر بعناية ليكون رفيقًا هادئًا لذكرك وصلاتك كل يوم"),
                    ui.lp(4)
                )
                b.addView(dev, ui.lp(18))

                val dua = LinearLayout(a)
                dua.orientation = LinearLayout.HORIZONTAL
                dua.gravity = Gravity.CENTER_VERTICAL
                dua.background = ui.round(ui.pal.chip, 20)
                dua.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
                val hp = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
                hp.marginEnd = ui.dp(12)
                dua.addView(ui.ic(Icons.HEART, ui.pal.accent), hp)
                val duaText = LinearLayout(a)
                duaText.orientation = LinearLayout.VERTICAL
                duaText.addView(ui.tv("لا تنسونا من صالح دعائكم", 16f, ui.pal.text, true))
                duaText.addView(
                    ui.note(
                        "اللهم اجعل هذا العمل خالصًا لوجهك الكريم، وانفع به كل من استخدمه. " +
                            "جزاكم الله خيرًا، وتقبّل منا ومنكم صالح الأعمال."
                    ),
                    ui.lp(4)
                )
                dua.addView(
                    duaText,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                )
                b.addView(dua, ui.lp(10))
            }, ui.lp(12)
        )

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
