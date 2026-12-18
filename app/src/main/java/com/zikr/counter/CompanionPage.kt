package com.zikr.counter

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/**
 * Companion gallery + settings: live animated previews by category, name,
 * temperament, on/off, mute today, clear learned memory. Everything here is
 * stored only in the companion's own preferences file.
 */
object CompanionPage {

    fun build(a: MainActivity): View {
        val ui = a.ui
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("رفيق يقين", "كل اختيار الرفيق وإعداداته هنا في صفحة واحدة، على جهازك من غير نت"))

        // back
        val back = ui.btn("رجوع", 1)
        back.setOnClickListener { a.closeSub() }
        root.addView(back, ui.lp(14))

        // on/off
        root.addView(
            ui.group(null, "تشغيل الرفيق وأصواته وتجوله", "يتجول حواليك ويشجعك، ودوسة عليه تخليه يتكلم في فقاعة تفكير", true) { b ->
                ui.addSwitch(
                    b, "تشغيل الرفيق",
                    "إيقافه بيرجع التطبيق زي ما كان بالظبط، من غير ما يمس بياناتك",
                    CompanionPrefs.enabled(a)
                ) { v ->
                    CompanionPrefs.setEnabled(a, v)
                    a.companionRebuild()
                }
                ui.addSwitch(
                    b, "أصوات الرفيق",
                    "مؤثرات خفيفة وهادية لكلامه واحتفاله، وبتسكت مع الصامت ووقت الصلاة وبره التطبيق",
                    CompanionPrefs.soundEnabled(a)
                ) { v -> CompanionPrefs.setSoundEnabled(a, v) }
                ui.addSwitch(
                    b, "تجول الرفيق",
                    "يتحرك حواليك ويحاورك أثناء التصفح، واسحبه لأي مكان عشان تثبته",
                    CompanionPrefs.roamEnabled(a)
                ) { v ->
                    CompanionPrefs.setRoamEnabled(a, v)
                    a.companionRebuild()
                }
            }, ui.lp(14)
        )

        // gallery by category, live previews
        for (cat in CompanionChars.categories) {
            val chars = CompanionChars.list.withIndex().filter { it.value.category == cat }
            if (chars.isEmpty()) continue
            root.addView(
                ui.group(null, "فئة " + cat, null, true) { b ->
                    var row: LinearLayout? = null
                    for ((n, item) in chars.withIndex()) {
                        if (n % 2 == 0) {
                            val r = LinearLayout(a)
                            r.orientation = LinearLayout.HORIZONTAL
                            b.addView(r, ui.lp(10))
                            row = r
                        }
                        val card = charCard(a, item.index)
                        val p = LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                        )
                        p.marginStart = ui.dp(5); p.marginEnd = ui.dp(5)
                        row?.addView(card, p)
                    }
                    if (chars.size % 2 == 1) {
                        val spacer = View(a)
                        val p = LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                        )
                        p.marginStart = ui.dp(5); p.marginEnd = ui.dp(5)
                        row?.addView(spacer, p)
                    }
                }, ui.lp(14)
            )
        }

        // name + temperament
        root.addView(
            ui.group(null, "الاسم والطبع", "الاسم اللي تناديه بيه، وطريقة كلامه معاك", true) { b ->
                val nameInput = EditText(a)
                nameInput.setText(CompanionPrefs.name(a))
                nameInput.hint = "اسم الرفيق"
                nameInput.inputType = InputType.TYPE_CLASS_TEXT
                nameInput.setTextColor(ui.pal.text)
                nameInput.setHintTextColor(ui.pal.sub)
                nameInput.background = ui.round(ui.pal.chip, 14)
                nameInput.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                nameInput.textSize = if (ui.elderly) 18f else 15.5f
                nameInput.typeface = ui.bodyFace
                b.addView(nameInput, ui.lp(8))
                val save = ui.btn("احفظ الاسم", 0)
                save.setOnClickListener {
                    val n = nameInput.text.toString().trim()
                    if (n.isEmpty()) {
                        Toast.makeText(a, "اكتب اسم الأول", Toast.LENGTH_SHORT).show()
                    } else {
                        CompanionPrefs.setName(a, n)
                        a.companionRebuild()
                        Toast.makeText(a, "بقى اسمه " + n, Toast.LENGTH_SHORT).show()
                    }
                }
                b.addView(save, ui.lp(10))
                ui.addChoices(
                    b, "طبع الرفيق", listOf("هادي", "مرح", "حازم"),
                    CompanionPrefs.temperament(a)
                ) { i ->
                    CompanionPrefs.setTemperament(a, i)
                    a.companionRefresh()
                }
            }, ui.lp(14)
        )

        // memory / privacy
        root.addView(
            ui.group(null, "ذاكرة الرفيق", "بيتعلم عاداتك على جهازك بس، ومفيش حاجة بتطلع بره", true) { b ->
                val usual = CompanionMemory.usualWirdHour(a)
                val usualText = if (usual >= 0)
                    "اتعلم إن وردك بيكمل حوالين الساعة " + usual
                else "لسه بيتعلم وقت وردك المعتاد"
                val days = CompanionMemory.activeDays(a)
                val bond = when {
                    days >= 60 -> "رفيق عمر 💜"
                    days >= 30 -> "صاحب جدع 💙"
                    days >= 14 -> "صديق قريب 💚"
                    days >= 7 -> "بدأنا نتعود على بعض 💛"
                    days >= 3 -> "لسه بنتعرف 🧡"
                    else -> "أول أيامنا سوا ❤️"
                }
                b.addView(ui.note(
                    "رابطتكم: " + bond + " — معاك من " + days + " يوم. " +
                        usualText + ". مفيش عقاب على يوم فات، بنكمل من مكاننا."
                ), ui.lp(6))
                val mute = ui.btn("اسكت النهارده", 1)
                mute.setOnClickListener {
                    CompanionPrefs.muteToday(a)
                    Toast.makeText(a, "الرفيق هيسكت لآخر النهارده", Toast.LENGTH_SHORT).show()
                }
                b.addView(mute, ui.lp(10))
                val clear = ui.btn("امسح ذاكرته المتعلمة", 2)
                clear.setOnClickListener {
                    CompanionPrefs.clearMemory(a)
                    a.companionRefresh()
                    Toast.makeText(
                        a, "ذاكرة الرفيق اتمسحت، وبيانات التطبيق زي ما هي",
                        Toast.LENGTH_LONG
                    ).show()
                }
                b.addView(clear, ui.lp(8))
            }, ui.lp(14)
        )

        val sv: ScrollView = ui.scroll(root)
        return sv
    }

    private fun charCard(a: MainActivity, index: Int): View {
        val ui = a.ui
        val ch = CompanionChars.list[index]
        val selected = CompanionPrefs.character(a) == index
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.background = ui.round(
            if (selected) ui.withAlpha(ui.pal.accent, 40) else ui.pal.chip, 20,
            if (selected) ui.pal.accent else 0
        )
        card.setPadding(ui.dp(10), ui.dp(12), ui.dp(10), ui.dp(12))

        val preview = CompanionView(a)
        preview.character = index
        preview.mood = if (selected) CompanionMood.HAPPY else CompanionMood.NORMAL
        val size = ui.dp(if (ui.elderly) 104 else 88)
        card.addView(preview, LinearLayout.LayoutParams(size, size))

        val label = ui.tv(ch.label, 15.5f, ui.pal.text, true)
        label.gravity = Gravity.CENTER
        card.addView(label, ui.lp(6))
        val state = ui.note(if (selected) "رفيقك الحالي ✓" else "دوس للاختيار")
        state.gravity = Gravity.CENTER
        card.addView(state, ui.lp(2))

        card.alpha = 0f
        card.scaleX = 0.8f; card.scaleY = 0.8f
        card.post {
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
                .setStartDelay((index % 6) * 45L)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.4f)).start()
        }
        card.setOnClickListener {
            CompanionPrefs.setCharacter(a, index)
            if (!CompanionPrefs.enabled(a)) CompanionPrefs.setEnabled(a, true)
            a.companionRebuild()
            Toast.makeText(a, "رفيقك بقى " + ch.label, Toast.LENGTH_SHORT).show()
            a.openSub(build(a))
        }
        ui.ripple(card)
        return card
    }
}
