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
        root.addView(ui.pageTitle("الإعدادات", null))

        root.addView(
            ui.group(Icons.EYE, "سهولة الاستخدام", "خط أكبر وأزرار أوضح", false) { b ->
                ui.addSwitch(
                    b, "تشغيل وضع كبار السن",
                    null,
                    prefs.getBoolean("elderly", false)
                ) { v ->
                    Prefs.setBool(a, "elderly", v)
                    a.refreshAppearance()
                }
            }, ui.lp(12)
        )

        root.addView(
            ui.group(null, "رفيق يقين", "اختياره وإعداداته", true) { b ->
                val pick = ui.btn("اختار رفيقك وإعداداته", 1)
                pick.setOnClickListener { a.openSub(CompanionPage.build(a)) }
                b.addView(pick, ui.lp(10))
                b.addView(ui.note(
                    "المعرض بالفئات والاسم والطبع ومفاتيح التشغيل والصوت والتجول والكتم ومسح الذاكرة، كلها هناك في مكان واحد."
                ), ui.lp(8))
            }, ui.lp(14)
        )

        root.addView(
            ui.group(Icons.DROP, "المظهر", "دوس على أي اختيار يطبق فورًا وانت في مكانك", true) { b ->
                // Screen mode: one row of chips, applies in place.
                ui.addChoices(
                    b, "وضع الشاشة", listOf("تلقائي", "فاتح", "داكن", "أسود"),
                    prefs.getInt(Keys.MODE, 0).coerceIn(0, 3)
                ) { i ->
                    Prefs.setInt(a, Keys.MODE, i)
                    a.refreshAppearance()
                }

                // Living themes: compact 3-across grid, name only.
                b.addView(ui.tv("الثيمات الحية", 15f, ui.pal.text, true), ui.lp(14))
                val livingInfo = listOf(
                    "بدون" to 0, "سماء الصلاة" to 1, "المحراب الحي" to 2,
                    "حديقة النور" to 3, "بحر السكينة" to 4
                )
                val curLiving = prefs.getInt(Keys.LIVING, 0).coerceIn(0, 4)
                var lrow: LinearLayout? = null
                for ((idx, info) in livingInfo.withIndex()) {
                    if (idx % 3 == 0) {
                        val r = LinearLayout(a)
                        r.orientation = LinearLayout.HORIZONTAL
                        b.addView(r, ui.lp(8))
                        lrow = r
                    }
                    val card = livingCard(a, info.first, info.second, info.second == curLiving) {
                        Prefs.setInt(a, Keys.LIVING, info.second)
                        a.refreshAppearance()
                    }
                    val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                    lrow?.addView(card, p)
                }
                // fill the last row so cards stay equal width
                if (livingInfo.size % 3 != 0) {
                    repeat(3 - livingInfo.size % 3) {
                        val p = LinearLayout.LayoutParams(0, 1, 1f)
                        p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                        lrow?.addView(View(a), p)
                    }
                }

                // Colour themes: polished 3-across cards, one tap applies in place.
                b.addView(ui.tv("لون الثيم", 15f, ui.pal.text, true), ui.lp(14))
                val curTheme = prefs.getInt(Keys.THEME, 0)
                var row: LinearLayout? = null
                for (i in Themes.fams.indices) {
                    if (i % 3 == 0) {
                        val r = LinearLayout(a)
                        r.orientation = LinearLayout.HORIZONTAL
                        b.addView(r, ui.lp(8))
                        row = r
                    }
                    val card = themeCard(a, i, i == curTheme) {
                        Prefs.setInt(a, Keys.THEME, i)
                        a.refreshAppearance()
                    }
                    val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                    row?.addView(card, p)
                }

                // Custom colour: preset dots side by side + one hue slider.
                b.addView(ui.tv("لونك الخاص", 15f, ui.pal.text, true), ui.lp(14))
                val dotRow = LinearLayout(a)
                dotRow.orientation = LinearLayout.HORIZONTAL
                dotRow.gravity = Gravity.CENTER
                b.addView(dotRow, ui.lp(8))
                for (hueDeg in listOf(0, 30, 55, 130, 170, 205, 260, 320)) {
                    val col = android.graphics.Color.HSVToColor(
                        floatArrayOf(hueDeg.toFloat(), 0.72f, 0.72f)
                    )
                    val dot = FrameLayout(a)
                    val dg = GradientDrawable()
                    dg.shape = GradientDrawable.OVAL
                    dg.setColor(col)
                    if (curTheme == Themes.CUSTOM &&
                        prefs.getInt(Keys.THEME_CUSTOM, 0) == col
                    ) dg.setStroke(ui.dp(3), ui.pal.text)
                    dot.background = dg
                    dot.setOnClickListener {
                        Prefs.setInt(a, Keys.THEME_CUSTOM, col)
                        Prefs.setInt(a, Keys.THEME, Themes.CUSTOM)
                        a.refreshAppearance()
                    }
                    val p = LinearLayout.LayoutParams(ui.dp(34), ui.dp(34))
                    p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                    dotRow.addView(dot, p)
                }
                val hsvArr = FloatArray(3)
                val curCustom = prefs.getInt(Keys.THEME_CUSTOM, 0)
                if (curCustom != 0) android.graphics.Color.colorToHSV(curCustom, hsvArr)
                var hue = hsvArr[0]
                ui.addSlider(b, "درجة اللون", 360, hue.toInt(), { "$it°" },
                    onDone = { v ->
                        val col = android.graphics.Color.HSVToColor(
                            floatArrayOf(v.toFloat(), 0.72f, 0.72f)
                        )
                        Prefs.setInt(a, Keys.THEME_CUSTOM, col)
                        Prefs.setInt(a, Keys.THEME, Themes.CUSTOM)
                        a.refreshAppearance()
                    }) { v -> hue = v.toFloat() }

                // Font: chips row + two small buttons side by side.
                val names = listOf("Tajawal", "Almarai", "Amiri", "Ruqaa", "النظام")
                ui.addChoices(
                    b, "خط التطبيق", names,
                    prefs.getInt(Keys.UI_FONT, 0).coerceIn(0, 4)
                ) { i ->
                    Prefs.setInt(a, Keys.UI_FONT, i)
                    if (i >= Fonts.pairs.size || Fonts.isReady(a, i)) {
                        a.refreshAppearance()
                    } else {
                        Toast.makeText(a, "جاري تحميل الخط…", Toast.LENGTH_SHORT).show()
                        Fonts.download(a, i) { ok ->
                            a.runOnUiThread {
                                if (ok) a.refreshAppearance()
                                else Toast.makeText(
                                    a, "مقدرتش أحمّل الخط، اتأكد من النت",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
                val fontRow = LinearLayout(a)
                fontRow.orientation = LinearLayout.HORIZONTAL
                b.addView(fontRow, ui.lp(8))
                val pick = ui.btn("ملف خط من موبايلك", 1)
                pick.setOnClickListener { a.pickFile(102, "*/*") }
                val pp = LinearLayout.LayoutParams(0, ui.dp(46), 1f)
                pp.marginEnd = ui.dp(4)
                fontRow.addView(pick, pp)
                val reset = ui.btn("إلغاء المخصص", 1)
                reset.setOnClickListener {
                    Fonts.uiFile(a).delete()
                    a.refreshAppearance()
                }
                val rp = LinearLayout.LayoutParams(0, ui.dp(46), 1f)
                rp.marginStart = ui.dp(4)
                fontRow.addView(reset, rp)
            }, ui.lp(12)
        )

        ExtraSettings.addTo(a, root)

        root.addView(
            ui.group(Icons.INFO, "عن التطبيق", null, false) { b ->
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
     * One tap applies it immediately, in place.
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
        card.setPadding(ui.dp(6), ui.dp(14), ui.dp(6), ui.dp(12))

        val dot = FrameLayout(a)
        val dg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.accent, pal.accent2)
        )
        dg.shape = GradientDrawable.OVAL
        dg.setStroke(ui.dp(2), ui.withAlpha(pal.text, 90))
        dot.background = dg
        dot.elevation = ui.dp(4).toFloat()
        if (selected) {
            dot.addView(
                ui.ic(Icons.CHECK, pal.onAccent),
                FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.CENTER)
            )
        }
        card.addView(dot, LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)))

        val name = ui.tv(Themes.fams[i].name, 13f, pal.text, true)
        name.gravity = Gravity.CENTER
        card.addView(name, ui.lp(8))
        val bar = View(a)
        val barBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(pal.accent, pal.accent2)
        )
        barBg.cornerRadius = ui.dp(3).toFloat()
        bar.background = barBg
        val barLp = LinearLayout.LayoutParams(ui.dp(34), ui.dp(5))
        barLp.topMargin = ui.dp(7)
        card.addView(bar, barLp)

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
        a: MainActivity, title: String, mode: Int,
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
        card.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))

        // scene strip painted in the current accent
        val scene = object : View(a) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val w = width.toFloat(); val h = height.toFloat()
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                val sceneCols = when (mode) {
                    1 -> intArrayOf(0xFF0B1D3A.toInt(), 0xFF1D4E6B.toInt())
                    2 -> intArrayOf(0xFF2A1A08.toInt(), 0xFF6B4210.toInt())
                    3 -> intArrayOf(0xFF0E2E1C.toInt(), 0xFF2E7D52.toInt())
                    4 -> intArrayOf(0xFF06283D.toInt(), 0xFF14708F.toInt())
                    else -> intArrayOf(pal.preview, pal.card)
                }
                paint.shader = android.graphics.LinearGradient(
                    0f, 0f, w, h, sceneCols[0], sceneCols[1],
                    android.graphics.Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(0f, 0f, w, h, ui.dp(14).toFloat(), ui.dp(14).toFloat(), paint)
                paint.shader = null
                when (mode) {
                    1 -> { // sky: crescent + stars + arc
                        paint.color = pal.gold
                        canvas.drawCircle(w * 0.72f, h * 0.34f, h * 0.20f, paint)
                        paint.color = 0xFF14324E.toInt()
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
                        paint.color = 0xFF4A2E0C.toInt()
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
                        paint.color = 0xFF0B3D57.toInt()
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
            LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(62)
        ))
        val t = ui.tv(title, 13f, pal.text, true)
        t.gravity = Gravity.CENTER
        card.addView(t, ui.lp(6))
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
