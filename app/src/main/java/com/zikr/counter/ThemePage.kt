package com.zikr.counter

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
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
        root.addView(ui.pageTitle("الإعدادات", "كل حاجة في مكانها: المظهر، الرفيق، النسخ الاحتياطي"))

        root.addView(
            ui.group(Icons.EYE, "سهولة الاستخدام", "وضع كبار السن: خط أكبر وأزرار أوضح", false) { b ->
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
            ui.group(null, "رفيق يقين", "اختيار الرفيق وكل إعداداته في صفحة واحدة مرتبة", true) { b ->
                val pick = ui.btn("اختار رفيقك وإعداداته", 1)
                pick.setOnClickListener { a.openSub(CompanionPage.build(a)) }
                b.addView(pick, ui.lp(10))
                b.addView(ui.note(
                    "المعرض بالفئات والاسم والطبع ومفاتيح التشغيل والصوت والتجول والكتم ومسح الذاكرة، كلها هناك في مكان واحد."
                ), ui.lp(8))
            }, ui.lp(14)
        )

        root.addView(
            ui.group(Icons.DROP, "المظهر والخط", "الثيم والثيمات الحية وخط التطبيق — معاينة فورية قبل التطبيق", true) { b ->
                // ---------- instant preview state ----------
                var pendingTheme = prefs.getInt(Keys.THEME, 0)
                var pendingLiving = prefs.getInt(Keys.LIVING, 0).coerceIn(0, 4)
                var pendingCustom = prefs.getInt(Keys.THEME_CUSTOM, 0)
                if (pendingCustom == 0) pendingCustom =
                    android.graphics.Color.parseColor("#0E7C5B")

                fun pendingPal(): Pal = when {
                    pendingLiving > 0 && pendingTheme == Themes.CUSTOM ->
                        Themes.livingPalCustom(pendingCustom)
                    pendingLiving > 0 -> Themes.livingPal(pendingTheme)
                    pendingTheme == Themes.CUSTOM ->
                        Themes.buildCustom(pendingCustom, ui.dark, ui.black)
                    else -> Themes.build(pendingTheme, ui.dark, ui.black)
                }

                val previewBox = LinearLayout(a)
                previewBox.orientation = LinearLayout.VERTICAL
                b.addView(ui.tv("معاينة فورية", 15.5f, ui.pal.text, true), ui.lp(6))
                b.addView(previewBox, ui.lp(8))

                fun renderPreview() {
                    previewBox.removeAllViews()
                    val pal = pendingPal()
                    val phone = LinearLayout(a)
                    phone.orientation = LinearLayout.VERTICAL
                    val pg = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(pal.bg, pal.preview)
                    )
                    pg.cornerRadius = ui.dp(24).toFloat()
                    pg.setStroke(ui.dp(1), pal.line)
                    phone.background = pg
                    phone.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(12))

                    val titleRow = LinearLayout(a)
                    titleRow.orientation = LinearLayout.HORIZONTAL
                    titleRow.gravity = Gravity.CENTER_VERTICAL
                    titleRow.addView(ui.tv("يقين", 20f, pal.text, true),
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    val chip = ui.tv(
                        when (pendingLiving) {
                            1 -> "سماء الصلاة 🌙"
                            2 -> "المحراب الحي"
                            3 -> "حديقة النور"
                            4 -> "بحر السكينة"
                            else -> pal.name
                        }, 11.5f, pal.accent, true
                    )
                    chip.background = ui.round(ui.withAlpha(pal.accent, 34), 999)
                    chip.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4))
                    titleRow.addView(chip)
                    phone.addView(titleRow)

                    // mini card with icons in the pending accent
                    val mini = LinearLayout(a)
                    mini.orientation = LinearLayout.VERTICAL
                    val mg = GradientDrawable()
                    mg.setColor(pal.card)
                    mg.cornerRadius = ui.dp(18).toFloat()
                    mg.setStroke(ui.dp(1), pal.line)
                    mini.background = mg
                    mini.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
                    mini.addView(ui.tv("الصلاة الجاية", 13f, pal.sub, false))
                    mini.addView(ui.tv("المغرب ٥:٠٤", 22f, pal.text, true), ui.lp(2))
                    val iconRow = LinearLayout(a)
                    iconRow.orientation = LinearLayout.HORIZONTAL
                    for (spec in listOf(Icons.HOME, Icons.TARGET, Icons.WAVE, Icons.HEART, Icons.GEAR)) {
                        val tile = FrameLayout(a)
                        tile.background = ui.round(ui.withAlpha(pal.accent, 36), 12)
                        tile.addView(ui.ic(spec, pal.accent),
                            FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.CENTER))
                        val tp = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40))
                        tp.marginEnd = ui.dp(8)
                        iconRow.addView(tile, tp)
                    }
                    mini.addView(iconRow, ui.lp(10))
                    val btn = ui.tv("سبحان الله", 15f, pal.onAccent, true)
                    btn.gravity = Gravity.CENTER
                    val bg2 = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(pal.accent, pal.accent2)
                    )
                    bg2.cornerRadius = ui.dp(14).toFloat()
                    btn.background = bg2
                    btn.setPadding(0, ui.dp(11), 0, ui.dp(11))
                    mini.addView(btn, ui.lp(12))
                    phone.addView(mini, ui.lp(12))

                    // mini bottom nav
                    val nav = LinearLayout(a)
                    nav.orientation = LinearLayout.HORIZONTAL
                    nav.background = ui.round(pal.card, 16, pal.line)
                    nav.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))
                    val navSpecs = listOf(Icons.HOME, Icons.TARGET, Icons.CHECK, Icons.WAVE, Icons.GEAR)
                    for ((idx, spec) in navSpecs.withIndex()) {
                        val cell = FrameLayout(a)
                        if (idx == 0) cell.background =
                            ui.round(ui.withAlpha(pal.accent, 40), 999)
                        cell.addView(
                            ui.ic(spec, if (idx == 0) pal.accent else pal.sub),
                            FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.CENTER)
                        )
                        nav.addView(cell,
                            LinearLayout.LayoutParams(0, ui.dp(34), 1f))
                    }
                    phone.addView(nav, ui.lp(12))
                    previewBox.addView(phone)
                }
                renderPreview()

                val applyBtn = ui.btn("تطبيق الثيم", 0)
                applyBtn.setOnClickListener {
                    Prefs.setInt(a, Keys.THEME, pendingTheme)
                    Prefs.setInt(a, Keys.LIVING, pendingLiving)
                    Prefs.setInt(a, Keys.THEME_CUSTOM, pendingCustom)
                    a.recreate()
                }
                b.addView(applyBtn, ui.lp(12, ui.dp(52)))
                b.addView(ui.note("دوس على أي ثيم أو حرّك اللون، المعاينة فوق تتغير فورًا. التطبيق كله بيتلون بس لما تدوس «تطبيق الثيم»."), ui.lp(6))

                ui.addChoices(
                    b, "وضع الشاشة", listOf("تلقائي", "فاتح", "داكن", "أسود"),
                    prefs.getInt(Keys.MODE, 0).coerceIn(0, 3)
                ) { i ->
                    Prefs.setInt(a, Keys.MODE, i)
                    a.recreate()
                }

                // ---------- living themes ----------
                b.addView(ui.tv("الثيمات الحية التفاعلية", 15.5f, ui.pal.text, true), ui.lp(18))
                b.addView(ui.note("خلفيات حية بتتحرك وتتفاعل مع وقت الصلاة وعدّ الذكر ولمسك، وتتلون بلون الثيم اللي تختاره تحت."), ui.lp(4))
                val livingInfo = listOf(
                    Triple("بدون", "خلفية هادية ثابتة بلون الثيم", 0),
                    Triple("سماء الصلاة 🌙", "سماء بتتغير مع مواقيت الصلاة، وكل عدّة نجوم دهبية", 1),
                    Triple("المحراب الحي", "قوس محراب مضيء وأشعة نور وفانوس هلال يتمايل، والعدّ يطلع حلقة نور", 2),
                    Triple("حديقة النور", "بتلات وورق بيطير وتلال هادية، ويراعات بالليل، والعدّ يفتّح نور", 3),
                    Triple("بحر السكينة", "موج طبقات وقمر وانعكاسه بيبرق، لمسك يعمل تموّج والعدّ يرش نور", 4)
                )
                var lrow: LinearLayout? = null
                for ((idx, info) in livingInfo.withIndex()) {
                    if (idx % 2 == 0) {
                        val r = LinearLayout(a)
                        r.orientation = LinearLayout.HORIZONTAL
                        b.addView(r, ui.lp(10))
                        lrow = r
                    }
                    val card = livingCard(a, info.first, info.second, info.third,
                        info.third == pendingLiving) {
                        pendingLiving = info.third
                        renderPreview()
                    }
                    val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    p.marginStart = ui.dp(5); p.marginEnd = ui.dp(5)
                    lrow?.addView(card, p)
                }

                // ---------- colour families (original showcase) ----------
                b.addView(ui.tv("الثيم", 15.5f, ui.pal.text, true), ui.lp(18))
                b.addView(ui.note("الثيم بيتلون بيه التطبيق كله: الكروت والأيقونات والأزرار والتنقل والنصوص. كارت الأذان وكارت السلسلة البرتقالي ثابتين كما هما."), ui.lp(4))
                var row: LinearLayout? = null
                for (i in Themes.fams.indices) {
                    if (i % 2 == 0) {
                        val r = LinearLayout(a)
                        r.orientation = LinearLayout.HORIZONTAL
                        b.addView(r, ui.lp(10))
                        row = r
                    }
                    val card = themeCard(a, i, i == pendingTheme) {
                        pendingTheme = i
                        renderPreview()
                    }
                    val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    p.marginStart = ui.dp(5); p.marginEnd = ui.dp(5)
                    row?.addView(card, p)
                }

                // ---------- full custom colour ----------
                b.addView(ui.tv("لونك الخاص", 15.5f, ui.pal.text, true), ui.lp(18))
                b.addView(ui.note("اختر أي لون في الدنيا: درجة اللون وقوته، والمعاينة فوق توريك النتيجة على الأيقونات والكروت والأزرار فورًا."), ui.lp(4))
                val hsvArr = FloatArray(3)
                android.graphics.Color.colorToHSV(pendingCustom, hsvArr)
                var hue = hsvArr[0]
                var sat = (hsvArr[1] * 100).toInt().coerceIn(15, 100)
                fun applyCustom() {
                    pendingCustom = android.graphics.Color.HSVToColor(
                        floatArrayOf(hue, sat / 100f, 0.72f)
                    )
                    pendingTheme = Themes.CUSTOM
                    renderPreview()
                }
                ui.addSlider(b, "درجة اللون", 360, hue.toInt(), { "$it°" }) { v ->
                    hue = v.toFloat(); applyCustom()
                }
                // rainbow strip under the hue slider
                val strip = View(a)
                val rainbow = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(
                        android.graphics.Color.RED, android.graphics.Color.YELLOW,
                        android.graphics.Color.GREEN, android.graphics.Color.CYAN,
                        android.graphics.Color.BLUE, android.graphics.Color.MAGENTA,
                        android.graphics.Color.RED
                    )
                )
                rainbow.cornerRadius = ui.dp(999).toFloat()
                strip.background = rainbow
                b.addView(strip, ui.lp(2, ui.dp(10)))
                ui.addSlider(b, "قوة اللون", 100, sat, { "$it٪" }) { v ->
                    sat = v.coerceIn(15, 100); applyCustom()
                }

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
            }, ui.lp(14)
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

    /**
     * One colour family in the original showcase the user liked:
     * a big gradient circle with a drawn check when chosen, and the
     * family name under it, on the family's own background.
     * Tapping only previews; applying is the explicit button above.
     */
    private fun themeCard(
        a: MainActivity, i: Int, selected: Boolean, onPick: () -> Unit
    ): View {
        val ui = a.ui
        val pal = Themes.build(i, ui.dark, ui.black)
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER
        val bg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.bg, pal.preview)
        )
        bg.cornerRadius = ui.dp(20).toFloat()
        bg.setStroke(ui.dp(if (selected) 3 else 1), if (selected) pal.accent else pal.line)
        card.background = bg
        card.setPadding(ui.dp(10), ui.dp(16), ui.dp(10), ui.dp(14))

        val dot = FrameLayout(a)
        val dg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, pal.accent2)
        )
        dg.shape = GradientDrawable.OVAL
        dot.background = dg
        dot.elevation = ui.dp(4).toFloat()
        if (selected) {
            dot.addView(
                ui.ic(Icons.CHECK, pal.onAccent),
                FrameLayout.LayoutParams(ui.dp(24), ui.dp(24), Gravity.CENTER)
            )
        }
        card.addView(dot, LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)))

        val name = ui.tv(Themes.fams[i].name, 15.5f, pal.text, true)
        name.gravity = Gravity.CENTER
        card.addView(name, ui.lp(10))
        val cur = ui.tv(if (selected) "الثيم الحالي" else " ", 11.5f, pal.accent, false)
        cur.gravity = Gravity.CENTER
        card.addView(cur, ui.lp(3, ui.dp(20)))

        card.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start()
            } else if (e.action == MotionEvent.ACTION_UP ||
                e.action == MotionEvent.ACTION_CANCEL
            ) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                    .setInterpolator(android.view.animation.OvershootInterpolator(2f)).start()
            }
            false
        }
        card.setOnClickListener { onPick() }
        return card
    }

    /** One living theme: a painted scene strip, name and what it does. */
    private fun livingCard(
        a: MainActivity, title: String, desc: String, mode: Int,
        selected: Boolean, onPick: () -> Unit
    ): View {
        val ui = a.ui
        val pal = ui.pal
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(pal.card)
        bg.cornerRadius = ui.dp(20).toFloat()
        bg.setStroke(ui.dp(if (selected) 3 else 1), if (selected) pal.accent else pal.line)
        card.background = bg
        card.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))

        // scene strip painted in the current accent
        val scene = object : View(a) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val w = width.toFloat(); val h = height.toFloat()
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                paint.color = pal.preview
                canvas.drawRoundRect(0f, 0f, w, h, ui.dp(14).toFloat(), ui.dp(14).toFloat(), paint)
                when (mode) {
                    1 -> { // sky: crescent + stars + arc
                        paint.color = pal.gold
                        canvas.drawCircle(w * 0.72f, h * 0.34f, h * 0.20f, paint)
                        paint.color = pal.preview
                        canvas.drawCircle(w * 0.80f, h * 0.27f, h * 0.17f, paint)
                        paint.color = pal.gold
                        for (k in 0 until 9) {
                            canvas.drawCircle(
                                w * (0.10f + (k * 37 % 70) / 100f),
                                h * (0.14f + (k * 23 % 40) / 100f),
                                2.2f * ui.d, paint
                            )
                        }
                        paint.style = android.graphics.Paint.Style.STROKE
                        paint.strokeWidth = 2.5f * ui.d
                        paint.color = pal.accent
                        canvas.drawArc(
                            android.graphics.RectF(w * 0.08f, h * 0.25f, w * 0.92f, h * 1.25f),
                            180f, 180f, false, paint
                        )
                    }
                    2 -> { // mihrab arch + lamp
                        paint.style = android.graphics.Paint.Style.STROKE
                        paint.strokeWidth = 3f * ui.d
                        paint.color = pal.gold
                        val path = android.graphics.Path()
                        path.moveTo(w * 0.28f, h * 0.95f)
                        path.lineTo(w * 0.28f, h * 0.45f)
                        path.cubicTo(w * 0.28f, h * 0.16f, w * 0.42f, h * 0.08f, w * 0.5f, h * 0.08f)
                        path.cubicTo(w * 0.58f, h * 0.08f, w * 0.72f, h * 0.16f, w * 0.72f, h * 0.45f)
                        path.lineTo(w * 0.72f, h * 0.95f)
                        canvas.drawPath(path, paint)
                        paint.style = android.graphics.Paint.Style.FILL
                        paint.color = pal.gold
                        canvas.drawCircle(w * 0.5f, h * 0.38f, h * 0.10f, paint)
                        paint.color = pal.preview
                        canvas.drawCircle(w * 0.545f, h * 0.345f, h * 0.085f, paint)
                    }
                    3 -> { // garden: hills + petals
                        paint.color = ui.withAlpha(pal.accent, 150)
                        val path = android.graphics.Path()
                        path.moveTo(0f, h)
                        path.cubicTo(w * 0.3f, h * 0.55f, w * 0.55f, h * 0.85f, w, h * 0.62f)
                        path.lineTo(w, h); path.close()
                        canvas.drawPath(path, paint)
                        for (k in 0 until 10) {
                            paint.color = when (k % 3) {
                                0 -> pal.accent; 1 -> pal.accent2; else -> pal.gold
                            }
                            canvas.save()
                            canvas.translate(w * (0.10f + (k * 29 % 80) / 100f), h * (0.14f + (k * 31 % 45) / 100f))
                            canvas.rotate(k * 37f)
                            canvas.drawOval(
                                android.graphics.RectF(-6f * ui.d, -3f * ui.d, 6f * ui.d, 3f * ui.d),
                                paint
                            )
                            canvas.restore()
                        }
                    }
                    4 -> { // sea: moon + waves
                        paint.color = pal.gold
                        canvas.drawCircle(w * 0.74f, h * 0.26f, h * 0.16f, paint)
                        paint.color = pal.preview
                        canvas.drawCircle(w * 0.81f, h * 0.20f, h * 0.14f, paint)
                        paint.style = android.graphics.Paint.Style.STROKE
                        paint.strokeWidth = 2.6f * ui.d
                        paint.strokeCap = android.graphics.Paint.Cap.ROUND
                        for (layer in 0..2) {
                            paint.color = if (layer == 1) pal.accent2 else pal.accent
                            val path = android.graphics.Path()
                            val baseY = h * (0.55f + layer * 0.16f)
                            path.moveTo(0f, baseY)
                            var x = 0f
                            while (x <= w) {
                                path.lineTo(x, baseY + kotlin.math.sin(x / w * 12f + layer * 1.4f) * h * 0.045f)
                                x += w / 20f
                            }
                            canvas.drawPath(path, paint)
                        }
                    }
                    else -> { // none: calm dot
                        paint.color = pal.accent
                        canvas.drawCircle(w / 2f, h / 2f, h * 0.20f, paint)
                    }
                }
            }
        }
        card.addView(scene, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(64)
        ))
        val t = ui.tv(title, 15f, pal.text, true)
        card.addView(t, ui.lp(10))
        card.addView(ui.note(desc), ui.lp(3))
        val cur = ui.tv(if (selected) "مفعّل حاليًا" else " ", 11.5f, pal.accent, false)
        card.addView(cur, ui.lp(4, ui.dp(20)))
        card.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
            } else if (e.action == MotionEvent.ACTION_UP ||
                e.action == MotionEvent.ACTION_CANCEL
            ) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                    .setInterpolator(android.view.animation.OvershootInterpolator(2f)).start()
            }
            false
        }
        card.setOnClickListener { onPick() }
        return card
    }
}
