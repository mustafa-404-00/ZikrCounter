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

                // Living scene themes: real photographic scenes,
                // 2-across with their mood; one tap applies in place.
                b.addView(ui.tv("ثيمات المشاهد الحية", 15f, ui.pal.text, true), ui.lp(14))
                b.addView(ui.note("مشاهد حقيقية بتتنفس وبتتلون بلون ثيمك"), ui.lp(2))
                val livingInfo = listOf(
                    Triple("بدون", 0, "خلفية هادية بلون الثيم"),
                    Triple("سماء الصلاة", 1, "مسجد عند الفجر وبحيرة ساكنة"),
                    Triple("المحراب الحي", 2, "شوكولاتة ونحاس وفانوس دهبي"),
                    Triple("حديقة النور", 3, "زيتون ونور شمس ونافورة"),
                    Triple("بحر السكينة", 4, "قمر وموج وهدوء الليل")
                )
                val curLiving = prefs.getInt(Keys.LIVING, 0).coerceIn(0, 4)
                var lrow: LinearLayout? = null
                for ((idx, info) in livingInfo.withIndex()) {
                    if (idx % 2 == 0) {
                        val r = LinearLayout(a)
                        r.orientation = LinearLayout.HORIZONTAL
                        b.addView(r, ui.lp(8))
                        lrow = r
                    }
                    val card = livingCard(a, info.first, info.second, info.third, info.second == curLiving) {
                        Prefs.setInt(a, Keys.LIVING, info.second)
                        a.refreshAppearance()
                    }
                    val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                    lrow?.addView(card, p)
                }
                if (livingInfo.size % 2 != 0) {
                    val p = LinearLayout.LayoutParams(0, 1, 1f)
                    p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                    lrow?.addView(View(a), p)
                }

                // Theme identities: each card is a miniature of the
                // whole app in that theme — background, card, icon,
                // text and button — with its mood. One tap applies.
                b.addView(ui.tv("الثيمات", 15f, ui.pal.text, true), ui.lp(16))
                b.addView(ui.note("كل ثيم هوية كاملة: خلفية وأسطح وأيقونات ونصوص وأجواء"), ui.lp(2))
                val curTheme = prefs.getInt(Keys.THEME, 0)
                var row: LinearLayout? = null
                for ((pos, i) in Themes.displayIndices.withIndex()) {
                    if (pos % 2 == 0) {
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
                if (Themes.displayIndices.size % 2 != 0) {
                    val p = LinearLayout.LayoutParams(0, 1, 1f)
                    p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
                    row?.addView(View(a), p)
                }

                // Custom colour: one blending panel — a live miniature
                // of the app that repaints instantly while the spectrum
                // slider moves, tone chips beside it, preset dots below.
                b.addView(ui.tv("لونك الخاص", 15f, ui.pal.text, true), ui.lp(16))
                b.addView(ui.note("حرّك وشوف لونك بيتلون قدامك لحظة بلحظة"), ui.lp(2))
                customColourPanel(a, b)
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
     * A miniature of the whole app in one palette: blended background,
     * a card surface with an icon tile and text lines, an accent
     * button and a gold touch — the theme's identity at a glance.
     * Returns the mock plus painters so the custom-colour panel can
     * repaint it live while the slider moves.
     */
    private class Mock(
        val root: LinearLayout,
        val paint: (Pal) -> Unit
    )

    private fun miniMock(a: MainActivity, pal: Pal, heightDp: Int): Mock {
        val ui = a.ui
        val root = LinearLayout(a)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10))

        val headRow = LinearLayout(a)
        headRow.orientation = LinearLayout.HORIZONTAL
        headRow.gravity = Gravity.CENTER_VERTICAL
        val dot = View(a)
        val titleBar = View(a)
        val tbLp = LinearLayout.LayoutParams(ui.dp(46), ui.dp(8))
        tbLp.marginStart = ui.dp(7)
        headRow.addView(dot, LinearLayout.LayoutParams(ui.dp(16), ui.dp(16)))
        headRow.addView(titleBar, tbLp)
        root.addView(headRow)

        val card = LinearLayout(a)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setPadding(ui.dp(9), ui.dp(8), ui.dp(9), ui.dp(8))
        val tile = FrameLayout(a)
        val tileIcon = ui.ic(Icons2.MOON, pal.accent)
        tile.addView(tileIcon, FrameLayout.LayoutParams(ui.dp(16), ui.dp(16), Gravity.CENTER))
        card.addView(tile, LinearLayout.LayoutParams(ui.dp(30), ui.dp(30)))
        val lines = LinearLayout(a)
        lines.orientation = LinearLayout.VERTICAL
        val line1 = View(a)
        val line2 = View(a)
        lines.addView(line1, LinearLayout.LayoutParams(ui.dp(58), ui.dp(7)))
        val l2 = LinearLayout.LayoutParams(ui.dp(40), ui.dp(6))
        l2.topMargin = ui.dp(5)
        lines.addView(line2, l2)
        val linesLp = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        )
        linesLp.marginStart = ui.dp(9)
        card.addView(lines, linesLp)
        root.addView(card, ui.lp(9))

        val btnRow = LinearLayout(a)
        btnRow.orientation = LinearLayout.HORIZONTAL
        btnRow.gravity = Gravity.CENTER_VERTICAL
        val btn = View(a)
        btnRow.addView(btn, LinearLayout.LayoutParams(ui.dp(52), ui.dp(18)))
        val chip = View(a)
        val chipLp = LinearLayout.LayoutParams(ui.dp(30), ui.dp(18))
        chipLp.marginStart = ui.dp(7)
        btnRow.addView(chip, chipLp)
        root.addView(btnRow, ui.lp(9))
        root.minimumHeight = ui.dp(heightDp)

        fun grad(c1: Int, c2: Int, r: Int): GradientDrawable {
            val g = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(c1, c2)
            )
            g.cornerRadius = ui.dp(r).toFloat()
            return g
        }
        fun solid(col: Int, r: Int): GradientDrawable {
            val g = GradientDrawable()
            g.setColor(col)
            g.cornerRadius = ui.dp(r).toFloat()
            return g
        }
        val paint: (Pal) -> Unit = { p ->
            root.background = grad(p.bg, p.preview, p.radius)
            val dg = grad(p.accent, p.accent2, 999)
            dot.background = dg
            titleBar.background = solid(p.text, 999)
            val cg = solid(p.card, (p.radius - 6).coerceAtLeast(10))
            cg.setStroke(ui.dp(1), p.line)
            card.background = cg
            tile.background = solid(ui.withAlpha(p.accent, 40), 10)
            tileIcon.setTint(p.accent)
            line1.background = solid(p.text, 999)
            line2.background = solid(p.sub, 999)
            btn.background = grad(p.accent, p.accent2, 999)
            chip.background = solid(ui.withAlpha(p.gold, 90), 999)
        }
        paint(pal)
        return Mock(root, paint)
    }

    private fun pressFx(card: View) {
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
    }

    /**
     * One theme identity: the app miniature in that theme, its name
     * and mood under it. One tap applies it immediately, in place.
     */
    private fun themeCard(
        a: MainActivity, i: Int, selected: Boolean, onPick: () -> Unit
    ): View {
        val ui = a.ui
        val pal = Themes.build(i, ui.dark, ui.black)
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(ui.pal.card)
        bg.cornerRadius = ui.dp(pal.radius).toFloat()
        bg.setStroke(
            ui.dp(if (selected) 3 else 1),
            if (selected) pal.accent else ui.pal.line
        )
        card.background = bg
        card.setPadding(ui.dp(7), ui.dp(7), ui.dp(7), ui.dp(9))

        val mock = miniMock(a, pal, 96)
        card.addView(mock.root)

        val nameRow = LinearLayout(a)
        nameRow.orientation = LinearLayout.HORIZONTAL
        nameRow.gravity = Gravity.CENTER_VERTICAL
        val name = ui.tv(pal.name, 14.5f, ui.pal.text, true)
        nameRow.addView(
            name,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        if (selected) {
            val check = FrameLayout(a)
            val cg = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(pal.accent, pal.accent2)
            )
            cg.shape = GradientDrawable.OVAL
            check.background = cg
            check.addView(
                ui.ic(Icons.CHECK, pal.onAccent),
                FrameLayout.LayoutParams(ui.dp(14), ui.dp(14), Gravity.CENTER)
            )
            nameRow.addView(check, LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)))
        }
        val nrLp = ui.lp(8)
        nrLp.marginStart = ui.dp(4); nrLp.marginEnd = ui.dp(4)
        card.addView(nameRow, nrLp)
        val mood = ui.tv(pal.tagline, 11.5f, ui.pal.sub, false)
        val moodLp = ui.lp(2)
        moodLp.marginStart = ui.dp(4); moodLp.marginEnd = ui.dp(4)
        card.addView(mood, moodLp)

        pressFx(card)
        card.setOnClickListener { onPick() }
        return card
    }

    /** One living scene theme: the real scene photo, name and mood. */
    private fun livingCard(
        a: MainActivity, title: String, mode: Int, mood: String,
        selected: Boolean, onPick: () -> Unit
    ): View {
        val ui = a.ui
        val pal = ui.pal
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(pal.card)
        bg.cornerRadius = ui.dp(pal.radius).toFloat()
        bg.setStroke(ui.dp(if (selected) 3 else 1), if (selected) pal.accent else pal.line)
        card.background = bg
        card.setPadding(ui.dp(7), ui.dp(7), ui.dp(7), ui.dp(9))

        val frame = FrameLayout(a)
        val bmp = if (mode > 0) SceneAssets.bitmap(a, mode) else null
        if (bmp != null) {
            val iv = android.widget.ImageView(a)
            iv.setImageBitmap(bmp)
            iv.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            val clip = GradientDrawable()
            clip.setColor(android.graphics.Color.WHITE)
            clip.cornerRadius = ui.dp((pal.radius - 7).coerceAtLeast(10)).toFloat()
            frame.background = clip
            frame.clipToOutline = true
            frame.addView(
                iv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            // theme-colour blending wash over the photo
            val wash = View(a)
            wash.setBackgroundColor(ui.withAlpha(pal.accent, 34))
            frame.addView(
                wash,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        } else {
            val calm = View(a)
            val cg = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(pal.preview, pal.bg)
            )
            cg.cornerRadius = ui.dp((pal.radius - 7).coerceAtLeast(10)).toFloat()
            calm.background = cg
            frame.addView(
                calm,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            val moon = ui.ic(Icons2.MOON, pal.accent)
            frame.addView(
                moon,
                FrameLayout.LayoutParams(ui.dp(34), ui.dp(34), Gravity.CENTER)
            )
        }
        if (selected) {
            val check = FrameLayout(a)
            val cg = GradientDrawable()
            cg.shape = GradientDrawable.OVAL
            cg.setColor(pal.accent)
            check.background = cg
            check.addView(
                ui.ic(Icons.CHECK, pal.onAccent),
                FrameLayout.LayoutParams(ui.dp(14), ui.dp(14), Gravity.CENTER)
            )
            val cp = FrameLayout.LayoutParams(ui.dp(24), ui.dp(24), Gravity.TOP or Gravity.END)
            cp.topMargin = ui.dp(7); cp.marginEnd = ui.dp(7)
            frame.addView(check, cp)
        }
        card.addView(
            frame,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(96))
        )
        val t = ui.tv(title, 14.5f, pal.text, true)
        val tLp = ui.lp(8)
        tLp.marginStart = ui.dp(4); tLp.marginEnd = ui.dp(4)
        card.addView(t, tLp)
        val m = ui.tv(mood, 11.5f, pal.sub, false)
        val mLp = ui.lp(2)
        mLp.marginStart = ui.dp(4); mLp.marginEnd = ui.dp(4)
        card.addView(m, mLp)

        pressFx(card)
        card.setOnClickListener { onPick() }
        return card
    }

    /**
     * Custom colour, redesigned as one blending panel: a live app
     * miniature that repaints instantly while the spectrum slider
     * moves (no waiting for the finger to stop), the chosen colour
     * named and shown as a swatch, tone chips beside the slider,
     * preset dots below. Releasing the slider — or tapping a dot or
     * the apply button — applies the whole theme in place, keeping
     * the page, the open section and the scroll position.
     */
    private fun customColourPanel(a: MainActivity, b: LinearLayout) {
        val ui = a.ui
        val prefs = a.prefs
        val curCustom = prefs.getInt(Keys.THEME_CUSTOM, 0)
        val startCol = if (curCustom != 0) curCustom
        else android.graphics.Color.HSVToColor(floatArrayOf(24f, 0.72f, 0.72f))
        val hsvArr = FloatArray(3)
        android.graphics.Color.colorToHSV(startCol, hsvArr)
        var hue = hsvArr[0]
        var sat = hsvArr[1].coerceIn(0.25f, 0.95f)
        var value = hsvArr[2].coerceIn(0.35f, 0.95f)
        fun chosen(): Int =
            android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))

        val panel = LinearLayout(a)
        panel.orientation = LinearLayout.VERTICAL
        panel.background = ui.round(ui.pal.chip, ui.pal.radius)
        panel.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
        b.addView(panel, ui.lp(8))

        val mock = miniMock(
            a, Themes.buildCustom(chosen(), ui.dark, ui.black), 104
        )
        panel.addView(mock.root)

        // Chosen colour, clearly: swatch + friendly name + hex.
        val infoRow = LinearLayout(a)
        infoRow.orientation = LinearLayout.HORIZONTAL
        infoRow.gravity = Gravity.CENTER_VERTICAL
        val swatch = View(a)
        infoRow.addView(swatch, LinearLayout.LayoutParams(ui.dp(30), ui.dp(30)))
        val infoText = LinearLayout(a)
        infoText.orientation = LinearLayout.VERTICAL
        val nameTv = ui.tv("", 15f, ui.pal.text, true)
        val hexTv = ui.note("")
        infoText.addView(nameTv)
        infoText.addView(hexTv)
        val itLp = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        )
        itLp.marginStart = ui.dp(10)
        infoRow.addView(infoText, itLp)
        val applyBtn = ui.btn("طبّق لونك", 0)
        infoRow.addView(
            applyBtn,
            LinearLayout.LayoutParams(ui.dp(104), ui.dp(46))
        )
        panel.addView(infoRow, ui.lp(12))

        fun repaint() {
            val col = chosen()
            mock.paint(Themes.buildCustom(col, ui.dark, ui.black))
            val sg = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(col, Themes.customFam(col).accent2)
            )
            sg.shape = GradientDrawable.OVAL
            sg.setStroke(ui.dp(2), ui.pal.line)
            swatch.background = sg
            nameTv.text = colourName(hue, sat, value)
            hexTv.text = String.format("#%06X", col and 0xFFFFFF)
        }
        fun apply() {
            Prefs.setInt(a, Keys.THEME_CUSTOM, chosen())
            Prefs.setInt(a, Keys.THEME, Themes.CUSTOM)
            a.refreshAppearance()
        }
        applyBtn.setOnClickListener { apply() }

        // Spectrum slider: rainbow track, thumb in the chosen colour,
        // live repaint on every movement; release applies in place.
        val bar = android.widget.SeekBar(a)
        bar.max = 360
        bar.progress = hue.toInt()
        val spectrum = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                0xFFE53935.toInt(), 0xFFFB8C00.toInt(), 0xFFFDD835.toInt(),
                0xFF43A047.toInt(), 0xFF00ACC1.toInt(), 0xFF1E88E5.toInt(),
                0xFF8E24AA.toInt(), 0xFFE53935.toInt()
            )
        )
        spectrum.cornerRadius = ui.dp(999).toFloat()
        bar.progressDrawable = spectrum
        bar.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
        fun paintThumb() {
            val thumb = GradientDrawable()
            thumb.shape = GradientDrawable.OVAL
            thumb.setColor(chosen())
            thumb.setStroke(ui.dp(3), android.graphics.Color.WHITE)
            thumb.setSize(ui.dp(28), ui.dp(28))
            bar.thumb = thumb
        }
        bar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                hue = p.toFloat()
                repaint()
                paintThumb()
            }

            override fun onStartTrackingTouch(s: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(s: android.widget.SeekBar?) { apply() }
        })
        panel.addView(bar, ui.lp(6))

        // Tone chips beside each other: calm / rich / deep.
        val tones = listOf(
            Triple("هادي", 0.42f, 0.78f),
            Triple("غني", 0.72f, 0.72f),
            Triple("عميق", 0.82f, 0.48f)
        )
        val toneRow = LinearLayout(a)
        toneRow.orientation = LinearLayout.HORIZONTAL
        toneRow.background = ui.round(ui.pal.card, 16)
        toneRow.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
        val toneViews = ArrayList<android.widget.TextView>()
        fun paintTones() {
            for ((idx, t) in tones.withIndex()) {
                val on = kotlin.math.abs(sat - t.second) < 0.03f &&
                    kotlin.math.abs(value - t.third) < 0.03f
                toneViews[idx].background =
                    if (on) ui.round(chosen(), 12) else null
                toneViews[idx].setTextColor(
                    if (on) Themes.buildCustom(chosen(), ui.dark, ui.black).onAccent
                    else ui.pal.text
                )
            }
        }
        for (t in tones) {
            val ch = ui.tv(t.first, 13.5f, ui.pal.text, false)
            ch.gravity = Gravity.CENTER
            ch.setPadding(ui.dp(2), ui.dp(9), ui.dp(2), ui.dp(9))
            ch.setOnClickListener {
                sat = t.second; value = t.third
                repaint(); paintThumb(); paintTones()
            }
            toneRow.addView(
                ch,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            toneViews.add(ch)
        }
        panel.addView(toneRow, ui.lp(8))

        // Preset dots side by side, delicious first; one tap applies.
        val dotRow = LinearLayout(a)
        dotRow.orientation = LinearLayout.HORIZONTAL
        dotRow.gravity = Gravity.CENTER
        panel.addView(dotRow, ui.lp(12))
        val presets = listOf(
            0xFF9A5A30.toInt(), 0xFF6B7A2A.toInt(), 0xFFB97A12.toInt(),
            0xFF7A2E52.toInt(), 0xFF0E7C5B.toInt(), 0xFF0E7490.toInt(),
            0xFF7C3AED.toInt(), 0xFFBE3455.toInt()
        )
        for (col in presets) {
            val dot = FrameLayout(a)
            val dg = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(col, Themes.customFam(col).accent2)
            )
            dg.shape = GradientDrawable.OVAL
            if (prefs.getInt(Keys.THEME, 0) == Themes.CUSTOM && curCustom == col) {
                dg.setStroke(ui.dp(3), ui.pal.text)
            }
            dot.background = dg
            dot.setOnClickListener {
                val arr = FloatArray(3)
                android.graphics.Color.colorToHSV(col, arr)
                hue = arr[0]; sat = arr[1]; value = arr[2]
                apply()
            }
            val p = LinearLayout.LayoutParams(ui.dp(34), ui.dp(34))
            p.marginStart = ui.dp(4); p.marginEnd = ui.dp(4)
            dotRow.addView(dot, p)
        }

        repaint()
        paintThumb()
        paintTones()
    }

    /** Friendly Arabic name for a hue, so the choice is never a mystery. */
    private fun colourName(hue: Float, sat: Float, value: Float): String {
        if (sat < 0.14f) return if (value > 0.6f) "رمادي فاتح" else "رمادي غامق"
        val base = when {
            hue < 14f -> "أحمر"
            hue < 32f -> "شوكولاتي"
            hue < 48f -> "عسلي"
            hue < 66f -> "دهبي"
            hue < 86f -> "زيتي"
            hue < 112f -> "فستقي"
            hue < 150f -> "أخضر"
            hue < 176f -> "زمردي"
            hue < 202f -> "سماوي"
            hue < 240f -> "أزرق"
            hue < 282f -> "بنفسجي"
            hue < 318f -> "موف"
            hue < 346f -> "برقوقي"
            else -> "وردي"
        }
        val tone = when {
            value < 0.5f -> " عميق"
            sat < 0.5f -> " هادي"
            else -> " غني"
        }
        return base + tone
    }
}
