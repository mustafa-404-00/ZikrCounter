package com.zikr.counter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import java.util.Locale

object DhikrPage {

    private var testTts: TextToSpeech? = null

    fun build(a: MainActivity): View {
        val ui = a.ui
        val prefs = a.prefs
        val root = ui.pageRoot()
        root.addView(ui.pageTitle("الذكر الصوتي", "بيقرأ الذكر كل فترة بصوت واضح"))

        var dhikrBtn: Button? = null

        fun refreshBtn() {
            val b = dhikrBtn
            if (b != null) {
                val lab = prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL
                b.text = "الذكر: " + lab
            }
        }

        fun setDhikr(text: String, label: String) {
            prefs.edit().putString(Keys.R_TEXT, text).putString(Keys.LABEL, label).apply()
            refreshBtn()
            a.refreshPreviews()
        }

        fun customDhikr() {
            val box = LinearLayout(a)
            box.orientation = LinearLayout.VERTICAL
            box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4))
            val e1 = EditText(a)
            e1.hint = "نص الذكر (اللي يتقال بالصوت)"
            e1.setText(prefs.getString(Keys.R_TEXT, Cfg.DEFAULT_TEXT))
            val e2 = EditText(a)
            e2.hint = "اسم قصير يظهر على الدايرة"
            e2.setText(prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL))
            box.addView(e1)
            box.addView(e2)
            ui.dialog()
                .setTitle("ذكر مخصص")
                .setView(box)
                .setPositiveButton("حفظ") { _, _ ->
                    val t = e1.text.toString().trim()
                    var l = e2.text.toString().trim()
                    if (t.isNotEmpty()) {
                        if (l.isEmpty()) l = t
                        setDhikr(t, l)
                    }
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }

        fun pickDhikr() {
            val n = Cfg.dhikrs.size
            val names = Array(n + 1) { i ->
                if (i < n) Cfg.dhikrs[i].second else "ذكر مخصص…"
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

        fun testSpeak() {
            val text = prefs.getString(Keys.R_TEXT, Cfg.DEFAULT_TEXT) ?: Cfg.DEFAULT_TEXT
            val old = testTts
            if (old != null) {
                old.stop()
                old.shutdown()
            }
            testTts = TextToSpeech(a.applicationContext) { status ->
                val t = testTts
                if (status != TextToSpeech.SUCCESS || t == null) {
                    Toast.makeText(a, "محرك النطق مش شغال على الموبايل", Toast.LENGTH_LONG).show()
                } else {
                    val r = t.setLanguage(Locale("ar"))
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Toast.makeText(
                            a,
                            "صوت اللغة العربية مش متاح، نزّله من إعدادات محرك النطق",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        val bundle = Bundle()
                        bundle.putFloat(
                            TextToSpeech.Engine.KEY_PARAM_VOLUME,
                            prefs.getInt(Keys.R_VOL, 90) / 100f
                        )
                        t.setSpeechRate(prefs.getInt(Keys.R_RATE, 90) / 100f)
                        t.speak(text, TextToSpeech.QUEUE_FLUSH, bundle, "test")
                    }
                }
            }
        }

        root.addView(
            ui.group("الذكر والتكرار", null, true) { b ->
                ui.addSwitch(
                    b, "تشغيل التذكير الصوتي", null,
                    prefs.getBoolean(Keys.R_ON, false)
                ) { v -> Prefs.setBool(a, Keys.R_ON, v) }

                val dh = ui.btn("", 1)
                dhikrBtn = dh
                refreshBtn()
                dh.setOnClickListener { pickDhikr() }
                b.addView(dh, ui.lp(8, ui.dp(48)))

                ui.addSlider(
                    b, "يتكرر كل", 59,
                    (prefs.getInt(Keys.R_MIN, 5) - 1).coerceIn(0, 59),
                    { p -> (1 + p).toString() + " دقيقة" }
                ) { p -> Prefs.setInt(a, Keys.R_MIN, 1 + p) }
                ui.addSlider(
                    b, "عدد مرات القراءة في كل مرة", 9,
                    (prefs.getInt(Keys.R_REPEAT, 1) - 1).coerceIn(0, 9),
                    { p -> (1 + p).toString() }
                ) { p -> Prefs.setInt(a, Keys.R_REPEAT, 1 + p) }
            }, ui.lp(14)
        )

        root.addView(
            ui.group("الصوت", null, false) { b ->
                ui.addChoices(
                    b, "نوع الصوت", listOf("قراءة بصوت", "نغمة", "الاتنين"),
                    prefs.getInt(Keys.R_MODE, 0).coerceIn(0, 2)
                ) { i -> Prefs.setInt(a, Keys.R_MODE, i) }
                ui.addSlider(
                    b, "قوة الصوت", 90,
                    (prefs.getInt(Keys.R_VOL, 90) - 10).coerceIn(0, 90),
                    { p -> (10 + p).toString() + "%" }
                ) { p -> Prefs.setInt(a, Keys.R_VOL, 10 + p) }
                ui.addSlider(
                    b, "سرعة القراءة", 100,
                    (prefs.getInt(Keys.R_RATE, 90) - 50).coerceIn(0, 100),
                    { p -> (50 + p).toString() + "%" }
                ) { p -> Prefs.setInt(a, Keys.R_RATE, 50 + p) }

                val test = ui.btn("جرّب الصوت الآن", 0)
                test.setOnClickListener { testSpeak() }
                b.addView(test, ui.lp(16, ui.dp(48)))

                val ttsSet = ui.btn("إعدادات محرك النطق", 1)
                ttsSet.setOnClickListener {
                    try {
                        a.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                    } catch (e: Exception) {
                        try {
                            a.startActivity(Intent(Settings.ACTION_SETTINGS))
                        } catch (x: Exception) {
                        }
                    }
                }
                b.addView(ttsSet, ui.lp(8, ui.dp(48)))
            }, ui.lp(12)
        )

        root.addView(
            ui.group("التشغيل في الخلفية", null, false) { b ->
                ui.addSwitch(
                    b, "يشتغل والشاشة مقفولة", "بيستهلك بطارية أكتر شوية",
                    prefs.getBoolean(Keys.R_SCREEN, false)
                ) { v -> Prefs.setBool(a, Keys.R_SCREEN, v) }
                ui.addSwitch(
                    b, "يسكت لما الدايرة تختفي", "في الألعاب والتطبيقات اللي اخترتها",
                    prefs.getBoolean(Keys.R_QUIET, true)
                ) { v -> Prefs.setBool(a, Keys.R_QUIET, v) }
                ui.addSwitch(
                    b, "يزوّد العداد تلقائياً", "كل قراءة بتتحسب على العداد",
                    prefs.getBoolean(Keys.R_AUTO, false)
                ) { v -> Prefs.setBool(a, Keys.R_AUTO, v) }
                ui.addSwitch(
                    b, "ساعات محددة بس", "برة الساعات دي مفيش صوت",
                    prefs.getBoolean(Keys.R_WIN, false)
                ) { v -> Prefs.setBool(a, Keys.R_WIN, v) }
                ui.addSlider(
                    b, "من الساعة", 23,
                    prefs.getInt(Keys.R_FROM, 8).coerceIn(0, 23),
                    { p -> p.toString() + ":00" }
                ) { p -> Prefs.setInt(a, Keys.R_FROM, p) }
                ui.addSlider(
                    b, "إلى الساعة", 23,
                    prefs.getInt(Keys.R_TO, 22).coerceIn(0, 23),
                    { p -> p.toString() + ":00" }
                ) { p -> Prefs.setInt(a, Keys.R_TO, p) }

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
                b.addView(battery, ui.lp(14, ui.dp(48)))
            }, ui.lp(12)
        )

        return ui.scroll(root)
    }
}
