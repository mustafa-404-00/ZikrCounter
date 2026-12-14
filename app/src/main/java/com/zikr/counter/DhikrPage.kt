package com.zikr.counter

import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import java.io.FileInputStream

object SoundPage {

    private var player: MediaPlayer? = null
    private var playingIdx = -1

    private fun stopPreview() {
        val p = player
        if (p != null) {
            try {
                p.stop()
            } catch (e: Exception) {
            }
            p.release()
        }
        player = null
        playingIdx = -1
    }

    private fun currentIdx(a: MainActivity): Int {
        val list = Sounds.list(a)
        if (list.isEmpty()) return -1
        val sel = a.prefs.getInt(Keys.SND_SEL, list[0].first)
        for (s in list) {
            if (s.first == sel) return sel
        }
        return list[0].first
    }

    private fun togglePreview(a: MainActivity, idx: Int) {
        if (playingIdx == idx) {
            stopPreview()
            return
        }
        stopPreview()
        try {
            val mp = MediaPlayer()
            val fis = FileInputStream(Sounds.file(a, idx))
            mp.setDataSource(fis.fd)
            fis.close()
            val v = a.prefs.getInt(Keys.R_VOL, 90) / 100f
            mp.setVolume(v, v)
            mp.setOnCompletionListener { m ->
                m.release()
                player = null
                playingIdx = -1
            }
            mp.prepare()
            mp.start()
            player = mp
            playingIdx = idx
        } catch (e: Exception) {
            stopPreview()
            Toast.makeText(a, "مقدرتش أشغل الملف ده", Toast.LENGTH_LONG).show()
        }
    }

    private fun playTone(a: MainActivity) {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val r = RingtoneManager.getRingtone(a, uri)
            if (r != null) r.play()
        } catch (e: Exception) {
        }
    }

    private fun iconButton(a: MainActivity, spec: String, color: Int, onClick: () -> Unit): View {
        val ui = a.ui
        val box = FrameLayout(a)
        box.background = ui.round(ui.withAlpha(color, 34), 12)
        box.addView(ui.ic(spec, color), FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.CENTER))
        box.setOnClickListener { onClick() }
        ui.ripple(box)
        return box
    }

    private fun soundRow(a: MainActivity, idx: Int, name: String, selected: Boolean): View {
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
        if (selected) {
            mg.setColor(ui.pal.accent)
        } else {
            mg.setStroke(ui.dp(2), ui.pal.sub)
        }
        mark.background = mg
        if (selected) {
            mark.addView(
                ui.ic(Icons.CHECK, ui.pal.onAccent),
                FrameLayout.LayoutParams(ui.dp(16), ui.dp(16), Gravity.CENTER)
            )
        }
        row.addView(mark, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))

        val nm = ui.tv(name, 14.5f, ui.pal.text, false)
        nm.maxLines = 2
        val np = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        np.marginStart = ui.dp(12)
        row.addView(nm, np)

        val bp = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40))
        bp.marginStart = ui.dp(6)
        row.addView(iconButton(a, Icons.PLAY, ui.pal.accent) { togglePreview(a, idx) }, bp)
        val bp2 = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40))
        bp2.marginStart = ui.dp(6)
        row.addView(
            iconButton(a, Icons.TRASH, ui.c("#E0443A")) {
                ui.dialog()
                    .setTitle("حذف الصوت؟")
                    .setMessage(name)
                    .setPositiveButton("حذف") { _, _ ->
                        stopPreview()
                        Sounds.remove(a, idx)
                        a.recreate()
                    }
                    .setNegativeButton("إلغاء", null)
                    .show()
            }, bp2
        )

        row.setOnClickListener {
            Prefs.setInt(a, Keys.SND_SEL, idx)
            a.recreate()
        }
        return row
    }

    private fun timeBtn(a: MainActivity, label: String, key: String, def: Int): Button {
        val ui = a.ui
        val b = ui.btn("", 1)

        fun refresh() {
            b.text = label + "   " + Fmt.t12(a.prefs.getInt(key, def))
        }

        refresh()
        b.setOnClickListener {
            val cur = a.prefs.getInt(key, def)
            val theme = if (ui.dark) {
                android.R.style.Theme_Material_Dialog
            } else {
                android.R.style.Theme_Material_Light_Dialog
            }
            TimePickerDialog(
                a, theme,
                { _, h, m ->
                    Prefs.setInt(a, key, h * 60 + m)
                    refresh()
                },
                cur / 60, cur % 60, false
            ).show()
        }
        return b
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        stopPreview()
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("الذكر الصوتي", "يشتغل لوحده في الخلفية حتى لو الدايرة مقفولة"))

        // ------------------------------------------------ library
        root.addView(
            ui.group(Icons.NOTE, "مكتبة الأصوات", "الملفات اللي ضفتها", true) { b ->
                val sounds = Sounds.list(a)
                val sel = currentIdx(a)
                if (sounds.isEmpty()) {
                    b.addView(
                        ui.note("لسه مفيش أصوات. اضغط «إضافة ملف صوتي» واختار ملف من موبايلك (mp3 أو m4a أو wav)."),
                        ui.lp(4)
                    )
                }
                for (s in sounds) {
                    b.addView(soundRow(a, s.first, s.second, s.first == sel), ui.lp(10))
                }
                val add = ui.btn("+  إضافة ملف صوتي", 0)
                add.setOnClickListener { a.pickFile(101, "audio/*") }
                b.addView(add, ui.lp(14, ui.dp(50)))

                b.addView(
                    ui.tv("الصلاة على النبي ﷺ — نزّل بضغطة ⬇", 15.5f, ui.pal.text, true),
                    ui.lp(18)
                )
                b.addView(
                    ui.note("دوسة واحدة على أي صوت وينزل على طول ويبقى هو صوت التذكير."),
                    ui.lp(4)
                )
                val have = sounds.map { it.second }.toSet()
                for (cat in Sounds.catalog) {
                    val downloaded = have.contains(cat.name)
                    val r = LinearLayout(a)
                    r.orientation = LinearLayout.HORIZONTAL
                    r.gravity = Gravity.CENTER_VERTICAL
                    r.background = ui.round(ui.pal.chip, 16)
                    r.setPadding(ui.dp(14), ui.dp(10), ui.dp(10), ui.dp(10))
                    val texts = LinearLayout(a)
                    texts.orientation = LinearLayout.VERTICAL
                    texts.addView(ui.tv(cat.name, 15f, ui.pal.text, false))
                    texts.addView(ui.note(cat.sub))
                    r.addView(
                        texts,
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    val btn = ui.tv(
                        if (downloaded) "✓ موجود" else "⬇ تنزيل",
                        13.5f, if (downloaded) ui.pal.sub else ui.pal.onAccent, true
                    )
                    btn.background = ui.round(
                        if (downloaded) ui.withAlpha(ui.pal.accent, 30) else ui.pal.accent, 999
                    )
                    btn.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8))
                    r.addView(btn)
                    if (!downloaded) {
                        ui.ripple(r)
                        r.setOnClickListener {
                            btn.text = "بنزّل..."
                            r.isClickable = false
                            Toast.makeText(a, "بنزّل الصوت...", Toast.LENGTH_SHORT).show()
                            Sounds.addUrl(a, cat.name, cat.url) { ok ->
                                val msg = if (ok) {
                                    "تم، وبقى هو صوت التذكير ﷺ"
                                } else {
                                    "التنزيل فشل، اتأكد من النت"
                                }
                                Toast.makeText(a, msg, Toast.LENGTH_LONG).show()
                                a.recreate()
                            }
                        }
                    }
                    b.addView(r, ui.lp(8))
                }
                ui.addSwitch(
                    b, "تبديل بين الأصوات", "كل مرة يشتغل صوت من المكتبة بالترتيب",
                    prefs.getBoolean(Keys.SND_ROT, false)
                ) { v -> Prefs.setBool(a, Keys.SND_ROT, v) }
            }, ui.lp(14)
        )

        // ------------------------------------------------ main
        root.addView(
            ui.group(Icons.WAVE, "التذكير والتكرار", "كل قد إيه وكام مرة", true) { b ->
                ui.addSwitch(
                    b, "تشغيل التذكير الصوتي", "شغّال دايماً لحد ما تقفله انت",
                    prefs.getBoolean(Keys.R_ON, false)
                ) { v -> a.setReminder(v) }
                ui.addSlider(
                    b, "يتكرر كل", 59,
                    (prefs.getInt(Keys.R_MIN, 5) - 1).coerceIn(0, 59),
                    { p -> (1 + p).toString() + " دقيقة" }
                ) { p -> Prefs.setInt(a, Keys.R_MIN, 1 + p) }
                ui.addSlider(
                    b, "عدد مرات تشغيل الصوت في كل مرة", 49,
                    (prefs.getInt(Keys.R_REPEAT, 1) - 1).coerceIn(0, 49),
                    { p -> (1 + p).toString() }
                ) { p -> Prefs.setInt(a, Keys.R_REPEAT, 1 + p) }
                ui.addSlider(
                    b, "الفاصل بين كل مرة والتانية", 30,
                    prefs.getInt(Keys.R_GAP, 1).coerceIn(0, 30),
                    { p -> p.toString() + " ثانية" }
                ) { p -> Prefs.setInt(a, Keys.R_GAP, p) }
                ui.addSlider(
                    b, "قوة الصوت", 90,
                    (prefs.getInt(Keys.R_VOL, 90) - 10).coerceIn(0, 90),
                    { p -> (10 + p).toString() + "%" }
                ) { p -> Prefs.setInt(a, Keys.R_VOL, 10 + p) }
                ui.addChoices(
                    b, "نوع الصوت", listOf("ملف من المكتبة", "نغمة النظام"),
                    prefs.getInt(Keys.R_MODE, 0).coerceIn(0, 1)
                ) { i -> Prefs.setInt(a, Keys.R_MODE, i) }

                val test = ui.btn("جرّب الصوت", 0)
                test.setOnClickListener {
                    if (prefs.getInt(Keys.R_MODE, 0) == 1) {
                        playTone(a)
                    } else {
                        val idx = currentIdx(a)
                        if (idx < 0) {
                            Toast.makeText(a, "ضيف ملف صوتي الأول", Toast.LENGTH_SHORT).show()
                        } else {
                            togglePreview(a, idx)
                        }
                    }
                }
                b.addView(test, ui.lp(16, ui.dp(50)))
            }, ui.lp(12)
        )

        // ------------------------------------------------ schedule
        root.addView(
            ui.group(Icons2.CLOCK, "جدول التشغيل", "حدد الفترة اللي يشتغل فيها", false) { b ->
                ui.addSwitch(
                    b, "تحديد وقت للتشغيل", "برة الفترة دي مفيش صوت",
                    prefs.getBoolean(Keys.R_WIN, false)
                ) { v -> Prefs.setBool(a, Keys.R_WIN, v) }
                b.addView(timeBtn(a, "من", K4.W_FROM, 480), ui.lp(10, ui.dp(50)))
                b.addView(timeBtn(a, "إلى", K4.W_TO, 1320), ui.lp(8, ui.dp(50)))
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons2.MOON, "وضع النوم", "سكوت تام في وقت راحتك", false) { b ->
                ui.addSwitch(
                    b, "تفعيل وضع النوم", "مفيش أي صوت في الفترة دي",
                    prefs.getBoolean(K4.SLEEP, false)
                ) { v -> Prefs.setBool(a, K4.SLEEP, v) }
                b.addView(timeBtn(a, "من", K4.S_FROM, 1380), ui.lp(10, ui.dp(50)))
                b.addView(timeBtn(a, "إلى", K4.S_TO, 360), ui.lp(8, ui.dp(50)))
            }, ui.lp(12)
        )

        // ------------------------------------------------ options
        var labelBtn: Button? = null

        fun refreshLabel() {
            val bt = labelBtn
            if (bt != null) {
                val lab = prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL
                bt.text = "الاسم: " + lab
            }
        }

        fun setDhikr(text: String, label: String) {
            prefs.edit().putString(Keys.R_TEXT, text).putString(Keys.LABEL, label).apply()
            refreshLabel()
            a.refreshPreviews()
        }

        fun customDhikr() {
            val box = LinearLayout(a)
            box.orientation = LinearLayout.VERTICAL
            box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4))
            val e1 = EditText(a)
            e1.hint = "اسم الذكر"
            e1.setText(prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL))
            box.addView(e1)
            ui.dialog()
                .setTitle("ذكر مخصص")
                .setView(box)
                .setPositiveButton("حفظ") { _, _ ->
                    val t = e1.text.toString().trim()
                    if (t.isNotEmpty()) setDhikr(t, t)
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }

        fun pickDhikr() {
            val n = Cfg.dhikrs.size
            val names = Array(n + 1) { i ->
                if (i < n) Cfg.dhikrs[i].second else "اسم مخصص…"
            }
            ui.dialog()
                .setTitle("اختار الذكر")
                .setItems(names) { _, which ->
                    if (which < n) {
                        setDhikr(Cfg.dhikrs[which].first, Cfg.dhikrs[which].second)
                    } else {
                        customDhikr()
                    }
                }
                .show()
        }

        root.addView(
            ui.group(Icons.MOVE, "خيارات", "الشاشة المقفولة، الألعاب، والعدّ", false) { b ->
                ui.addSwitch(
                    b, "يشتغل والشاشة مقفولة", "ضروري عشان يفضل شغال دايماً",
                    prefs.getBoolean(Keys.R_SCREEN, true)
                ) { v -> Prefs.setBool(a, Keys.R_SCREEN, v) }
                ui.addSwitch(
                    b, "يسكت في الألعاب", "لو فتحت لعبة أو تطبيق من قايمة الإخفاء",
                    prefs.getBoolean(Keys.R_QUIET, true)
                ) { v -> Prefs.setBool(a, Keys.R_QUIET, v) }
                ui.addSwitch(
                    b, "يزوّد العدّاد تلقائياً", "كل مرة صوت بتتحسب على العدّاد",
                    prefs.getBoolean(Keys.R_AUTO, false)
                ) { v -> Prefs.setBool(a, Keys.R_AUTO, v) }

                val lb = ui.btn("", 1)
                labelBtn = lb
                refreshLabel()
                lb.setOnClickListener { pickDhikr() }
                b.addView(lb, ui.lp(10, ui.dp(48)))

                val battery = ui.btn("إيقاف توفير البطارية للتطبيق", 1)
                battery.setOnClickListener {
                    try {
                        a.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + a.packageName)
                            )
                        )
                    } catch (e: Exception) {
                    }
                }
                b.addView(battery, ui.lp(8, ui.dp(48)))

                if (Build.VERSION.SDK_INT >= 31) {
                    val am = a.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    if (!am.canScheduleExactAlarms()) {
                        val ex = ui.btn("السماح بالمنبهات الدقيقة (لدقة التوقيت)", 0)
                        ex.setOnClickListener {
                            try {
                                a.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:" + a.packageName)
                                    )
                                )
                            } catch (e: Exception) {
                            }
                        }
                        b.addView(ex, ui.lp(8, ui.dp(48)))
                    }
                }
            }, ui.lp(12)
        )

        return ui.scroll(root)
    }
}
