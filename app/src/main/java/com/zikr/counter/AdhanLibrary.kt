package com.zikr.counter

import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast

object AdhanLibrary {

    private fun input(a: MainActivity, hint: String): EditText {
        val ui = a.ui
        val e = EditText(a)
        e.hint = hint
        e.setTextColor(ui.pal.text)
        e.setHintTextColor(ui.pal.sub)
        e.typeface = ui.bodyFace
        e.textSize = 15f
        e.inputType = InputType.TYPE_CLASS_TEXT
        e.background = ui.round(ui.pal.chip, 14)
        e.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        return e
    }

    private fun download(a: MainActivity, name: String, urls: List<String>, fajr: Boolean, refresh: () -> Unit) {
        Toast.makeText(a, "بنزّل الأذان...", Toast.LENGTH_SHORT).show()
        AdhanSounds.addUrl(a, name, urls, fajr) { ok ->
            val msg = if (ok) "تم، وبقى هو الأذان المختار" else "التنزيل فشل، اتأكد من النت"
            Toast.makeText(a, msg, Toast.LENGTH_LONG).show()
            if (ok) refresh()
        }
    }

    private fun urlDialog(a: MainActivity, refresh: () -> Unit) {
        val ui = a.ui
        val form = LinearLayout(a)
        form.orientation = LinearLayout.VERTICAL
        form.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(8))
        val fn = input(a, "اسم الأذان")
        val fu = input(a, "رابط مباشر لملف صوت (mp3)")
        form.addView(fn)
        form.addView(fu, ui.lp(10))
        ui.dialog().setTitle("إضافة من رابط").setView(form)
            .setPositiveButton("تنزيل") { _, _ ->
                val url = fu.text.toString().trim()
                var name = fn.text.toString().trim()
                if (name.isEmpty()) name = "أذان مضاف"
                if (url.startsWith("http")) {
                    download(a, name, listOf(url), false, refresh)
                } else {
                    Toast.makeText(a, "الرابط لازم يبدأ بـ http", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun row(a: MainActivity, box: LinearLayout, idx: Int, name: String, refresh: () -> Unit) {
        val ui = a.ui
        val p = a.prefs
        val tags = ArrayList<String>()
        if (p.getInt(AK.SEL, -1) == idx) tags.add("✓ أذان عادي")
        if (p.getInt(AK.SEL_FAJR, -2) == idx) tags.add("✓ أذان الفجر")
        val r = LinearLayout(a)
        r.orientation = LinearLayout.VERTICAL
        r.background = ui.round(ui.pal.chip, 16)
        r.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        r.addView(ui.tv(name, 15.5f, ui.pal.text, false))
        r.addView(ui.note(if (tags.isEmpty()) "اضغط للخيارات" else tags.joinToString("  •  ")))
        ui.ripple(r)
        r.setOnClickListener {
            val opts: Array<CharSequence> = if (idx >= 0) {
                arrayOf("تجربة", "أذان عادي", "أذان الفجر", "حذف")
            } else {
                arrayOf("تجربة", "أذان عادي", "أذان الفجر")
            }
            ui.dialog().setTitle(name).setItems(opts) { _, w ->
                when (w) {
                    0 -> {
                        val f = if (idx >= 0) AdhanSounds.file(a, idx) else null
                        AdhanPlayer.play(a, f, p.getInt(AK.VOL, 100) / 100f) { }
                    }
                    1 -> {
                        p.edit().putInt(AK.SEL, idx).apply()
                        refresh()
                    }
                    2 -> {
                        p.edit().putInt(AK.SEL_FAJR, idx).apply()
                        refresh()
                    }
                    3 -> {
                        AdhanSounds.remove(a, idx)
                        refresh()
                    }
                    else -> {
                    }
                }
            }.show()
        }
        box.addView(r, ui.lp(8))
    }

    private fun catalogRow(
        a: MainActivity, box: LinearLayout, cat: AdhanSounds.Cat,
        downloaded: Boolean, refresh: () -> Unit
    ) {
        val ui = a.ui
        val r = LinearLayout(a)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = android.view.Gravity.CENTER_VERTICAL
        r.background = ui.round(ui.pal.chip, 16)
        r.setPadding(ui.dp(14), ui.dp(10), ui.dp(10), ui.dp(10))
        val texts = LinearLayout(a)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(ui.tv(cat.name, 15.5f, ui.pal.text, false))
        if (cat.sub.isNotEmpty()) texts.addView(ui.note(cat.sub))
        r.addView(
            texts,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        val btn = ui.tv(
            if (downloaded) "✓ اختاره" else "⬇ نزّل واختاره",
            13.5f, if (downloaded) ui.pal.sub else ui.pal.onAccent, true
        )
        btn.background = ui.round(
            if (downloaded) ui.withAlpha(ui.pal.accent, 30) else ui.pal.accent, 999
        )
        btn.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8))
        r.addView(btn)
        ui.ripple(r)
        r.setOnClickListener {
            if (downloaded) {
                AdhanSounds.selectByName(a, cat.name, cat.fajr)
                Toast.makeText(a, "تم، بقى هو الأذان المختار", Toast.LENGTH_SHORT).show()
                refresh()
            } else {
                btn.text = "بنزّل..."
                r.isClickable = false
                download(a, cat.name, cat.urls, cat.fajr, refresh)
            }
        }
        box.addView(r, ui.lp(8))
    }

    fun build(a: MainActivity, refresh: () -> Unit): LinearLayout {
        val ui = a.ui
        val items = AdhanSounds.list(a)
        return ui.group(null, "مكتبة الأذان", items.size.toString() + " أذان مضاف", false) { box ->
            box.addView(ui.note("اضغط على أي أذان لتجربته أو اختياره للصلوات أو للفجر."), ui.lp(4))
            row(a, box, -1, "نغمة المنبه الافتراضية", refresh)
            for (s in items) row(a, box, s.first, s.second, refresh)

            val phone = ui.btn("إضافة أذان من الموبايل", 0)
            phone.setOnClickListener { a.pickFile(108, "audio/*") }
            box.addView(phone, ui.lp(14, ui.dp(50)))

            box.addView(
                ui.tv("نزّل أذان بصوت تحبه ⬇", 15.5f, ui.pal.text, true),
                ui.lp(18)
            )
            box.addView(
                ui.note("دوسة واحدة على أي صوت وينزل على طول ويتضاف لمكتبتك."),
                ui.lp(4)
            )
            val have = items.map { it.second }.toSet()
            var lastGroup = ""
            for (cat in AdhanSounds.catalog) {
                if (cat.group != lastGroup) {
                    lastGroup = cat.group
                    box.addView(ui.tv(cat.group, 14.5f, ui.pal.accent, true), ui.lp(14))
                }
                catalogRow(a, box, cat, have.contains(cat.name), refresh)
            }

            val url = ui.btn("إضافة من رابط", 1)
            url.setOnClickListener { urlDialog(a, refresh) }
            box.addView(url, ui.lp(8, ui.dp(50)))

            val same = ui.btn("الفجر زي الأذان العادي", 1)
            same.setOnClickListener {
                a.prefs.edit().putInt(AK.SEL_FAJR, -2).apply()
                refresh()
            }
            box.addView(same, ui.lp(8, ui.dp(50)))

            val stop = ui.btn("إيقاف التجربة", 2)
            stop.setOnClickListener { AdhanPlayer.stop(a) }
            box.addView(stop, ui.lp(8, ui.dp(50)))
        }
    }
}
