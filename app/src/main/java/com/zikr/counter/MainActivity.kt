package com.zikr.counter

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var prefs: SharedPreferences
    private lateinit var crashPrefs: SharedPreferences
    private lateinit var preview: TextView
    private val swatches = ArrayList<View>()
    private var usageText: TextView? = null
    private var dhikrBtn: Button? = null
    private var testTts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        prefs = Prefs.of(this)
        crashPrefs = getSharedPreferences("crash", MODE_PRIVATE)
        val old = crashPrefs.getString("log", null)

        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                crashPrefs.edit().putString("log", Log.getStackTraceString(e)).commit()
            } catch (x: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }

        if (old != null) {
            showCrash(old)
            return
        }
        try {
            buildUi()
        } catch (e: Throwable) {
            showCrash(Log.getStackTraceString(e))
        }
    }

    override fun onResume() {
        super.onResume()
        val t = usageText
        if (t != null) t.text = usageStatus()
    }

    override fun onDestroy() {
        val t = testTts
        if (t != null) {
            t.stop()
            t.shutdown()
        }
        super.onDestroy()
    }

    private fun usageStatus(): String {
        return if (hasUsageAccess(this)) {
            "✅ صلاحية الوصول لاستخدام التطبيقات مفعّلة"
        } else {
            "⚠️ الإخفاء حسب التطبيق وفي الألعاب محتاج تفعّل صلاحية الوصول لاستخدام التطبيقات"
        }
    }

    private fun showCrash(log: String) {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
        val title = TextView(this)
        title.text = "سبب الكراش (صوّر الشاشة وابعتها):"
        title.textSize = 18f
        val body = TextView(this)
        body.text = log.take(2000)
        body.textSize = 12f
        body.setTextIsSelectable(true)
        val scroll = ScrollView(this)
        scroll.addView(body)
        val clear = Button(this)
        clear.text = "مسح وإعادة المحاولة"
        clear.setOnClickListener {
            crashPrefs.edit().remove("log").apply()
            recreate()
        }
        root.addView(title)
        root.addView(clear)
        root.addView(scroll)
        setContentView(root)
    }

    private fun refreshPreview() {
        val p = preview.layoutParams
        p.width = Cfg.widthPx(prefs, ui.d)
        p.height = Cfg.heightPx(prefs, ui.d)
        preview.layoutParams = p
        Cfg.render(preview, prefs.getInt(Keys.COUNT, 0), prefs)
        Cfg.style(preview, prefs, ui.d)

        val sel = prefs.getInt(Keys.COLOR, 0).coerceIn(0, 9)
        for (i in swatches.indices) {
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(if (i == Cfg.CLEAR) Color.WHITE else Cfg.colorOf(prefs, i))
            g.setStroke(
                ui.dp(if (i == sel) 4 else 1),
                if (i == sel) ui.pal.text else ui.c("#BBBBBB")
            )
            swatches[i].background = g
        }
    }

    private fun refreshDhikrBtn() {
        val b = dhikrBtn ?: return
        val lab = prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL
        b.text = "الذكر: " + lab
    }

    private fun buildUi() {
        val pal = ui.pal
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(ui.dp(16), ui.dp(20), ui.dp(16), ui.dp(28))

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(pal.bg)
        scroll.addView(root)

        root.addView(ui.banner("عداد الأذكار", "«أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ»"))

        val themeBtn = ui.btn("الثيم: " + pal.name, 1)
        themeBtn.setOnClickListener {
            val names = Array(Themes.all.size) { Themes.all[it].name }
            AlertDialog.Builder(this)
                .setTitle("اختار الثيم")
                .setItems(names) { _, which ->
                    Prefs.setInt(this, Keys.THEME, which)
                    recreate()
                }
                .show()
        }
        root.addView(themeBtn, ui.lp(12, ui.dp(48)))

        preview = TextView(this)
        preview.gravity = Gravity.CENTER
        val previewBox = FrameLayout(this)
        previewBox.background = ui.round(pal.preview, 22)
        previewBox.addView(preview, FrameLayout.LayoutParams(ui.dp(80), ui.dp(80), Gravity.CENTER))
        root.addView(previewBox, ui.lp(12, ui.dp(210)))

        buildLook(root)
        buildBehavior(root)
        buildHide(root)
        buildReminder(root)
        buildActions(root)

        setContentView(scroll)
        refreshPreview()
    }

    // ------------------------------------------------------------------ look

    private fun buildLook(root: LinearLayout) {
        val look = ui.card()
        look.addView(ui.section("شكل الدايرة"))

        ui.addChoices(
            look, "الشكل", listOf("دايرة", "مربع بحواف", "كبسولة"),
            prefs.getInt(Keys.SHAPE, 0).coerceIn(0, 2)
        ) { i ->
            Prefs.setInt(this, Keys.SHAPE, i)
            refreshPreview()
        }
        ui.addSlider(
            look, "الحجم", 100,
            (prefs.getInt(Keys.SIZE, 80) - 40).coerceIn(0, 100),
            { p -> (40 + p).toString() }
        ) { p ->
            Prefs.setInt(this, Keys.SIZE, 40 + p)
            refreshPreview()
        }
        ui.addSlider(
            look, "حجم الرقم", 80,
            (prefs.getInt(Keys.TEXT_SCALE, 100) - 60).coerceIn(0, 80),
            { p -> (60 + p).toString() + "%" }
        ) { p ->
            Prefs.setInt(this, Keys.TEXT_SCALE, 60 + p)
            refreshPreview()
        }
        ui.addSlider(
            look, "الشفافية", 80,
            (prefs.getInt(Keys.ALPHA, 90) - 20).coerceIn(0, 80),
            { p -> (20 + p).toString() + "%" }
        ) { p ->
            Prefs.setInt(this, Keys.ALPHA, 20 + p)
            refreshPreview()
        }

        look.addView(ui.label("اللون"), ui.lp(14))
        val rows = arrayOf(LinearLayout(this), LinearLayout(this))
        for (r in rows) {
            r.orientation = LinearLayout.HORIZONTAL
            r.gravity = Gravity.CENTER
            look.addView(r, ui.lp(8))
        }
        for (i in Cfg.colors.indices) {
            val sw = TextView(this)
            sw.gravity = Gravity.CENTER
            sw.textSize = 10f
            if (i == Cfg.CLEAR) {
                sw.text = "شفاف"
                sw.setTextColor(ui.c("#444444"))
            }
            if (i == Cfg.CUSTOM) {
                sw.text = "حر"
                sw.setTextColor(Color.WHITE)
            }
            sw.setOnClickListener {
                Prefs.setInt(this, Keys.COLOR, i)
                refreshPreview()
            }
            swatches.add(sw)
            val p = LinearLayout.LayoutParams(ui.dp(44), ui.dp(44))
            p.setMargins(ui.dp(5), 0, ui.dp(5), 0)
            rows[i / 5].addView(sw, p)
        }

        ui.addSlider(
            look, "درجة اللون الحر", 360,
            prefs.getInt(Keys.CUSTOM_H, 150).coerceIn(0, 360),
            { p -> p.toString() + "°" }
        ) { p -> applyCustomColor(p, prefs.getInt(Keys.CUSTOM_V, 80)) }
        ui.addSlider(
            look, "سطوع اللون الحر", 70,
            (prefs.getInt(Keys.CUSTOM_V, 80) - 30).coerceIn(0, 70),
            { p -> (30 + p).toString() + "%" }
        ) { p -> applyCustomColor(prefs.getInt(Keys.CUSTOM_H, 150), 30 + p) }

        ui.addSwitch(
            look, "تدرج لوني", "لون بيتدرج من الفاتح للغامق",
            prefs.getBoolean(Keys.GRADIENT, false)
        ) { v ->
            Prefs.setBool(this, Keys.GRADIENT, v)
            refreshPreview()
        }

        ui.addSlider(
            look, "سُمك الإطار", 8,
            prefs.getInt(Keys.BORDER_W, 0).coerceIn(0, 8),
            { p -> if (p == 0) "بدون" else p.toString() }
        ) { p ->
            Prefs.setInt(this, Keys.BORDER_W, p)
            refreshPreview()
        }

        val borderIdx = intArrayOf(Cfg.GOLD, Cfg.WHITE, Cfg.DARK, 0)
        var selBorder = 0
        for (i in borderIdx.indices) {
            if (borderIdx[i] == prefs.getInt(Keys.BORDER_C, Cfg.GOLD)) selBorder = i
        }
        ui.addChoices(
            look, "لون الإطار", listOf("ذهبي", "أبيض", "داكن", "زمردي"), selBorder
        ) { i ->
            Prefs.setInt(this, Keys.BORDER_C, borderIdx[i])
            refreshPreview()
        }

        ui.addChoices(
            look, "خط الرقم", listOf("عادي", "عريض", "سيريف", "سيريف عريض"),
            prefs.getInt(Keys.FONT, 1).coerceIn(0, 3)
        ) { i ->
            Prefs.setInt(this, Keys.FONT, i)
            refreshPreview()
        }

        ui.addSwitch(
            look, "أرقام عربية (١٢٣)", null,
            prefs.getBoolean(Keys.ARABIC, false)
        ) { v ->
            Prefs.setBool(this, Keys.ARABIC, v)
            refreshPreview()
        }
        ui.addSwitch(
            look, "اسم الذكر تحت الرقم", "الاسم بتختاره من قسم الذكر الصوتي",
            prefs.getBoolean(Keys.SHOW_LABEL, false)
        ) { v ->
            Prefs.setBool(this, Keys.SHOW_LABEL, v)
            refreshPreview()
        }
        root.addView(look, ui.lp(12))
    }

    private fun applyCustomColor(h: Int, v: Int) {
        val col = Color.HSVToColor(floatArrayOf(h.toFloat(), 0.85f, v / 100f))
        prefs.edit()
            .putInt(Keys.CUSTOM_H, h)
            .putInt(Keys.CUSTOM_V, v)
            .putInt(Keys.CUSTOM_COLOR, col)
            .putInt(Keys.COLOR, Cfg.CUSTOM)
            .apply()
        refreshPreview()
    }

    // -------------------------------------------------------------- behavior

    private fun buildBehavior(root: LinearLayout) {
        val beh = ui.card()
        beh.addView(ui.section("الحركة والسلوك"))
        ui.addSwitch(
            beh, "تلتصق بحافة الشاشة", "بعد ما تسيبها بتروح لأقرب حافة",
            prefs.getBoolean(Keys.SNAP, false)
        ) { v -> Prefs.setBool(this, Keys.SNAP, v) }
        ui.addSwitch(
            beh, "نصها يدخل في الحافة", "مع الالتصاق، نص الدايرة بس هو اللي يبان",
            prefs.getBoolean(Keys.PEEK, false)
        ) { v -> Prefs.setBool(this, Keys.PEEK, v) }
        ui.addSwitch(
            beh, "تبهت لما متستخدمهاش", "بعد 3 ثواني من آخر لمسة بتبقى أشفّ",
            prefs.getBoolean(Keys.FADE, false)
        ) { v -> Prefs.setBool(this, Keys.FADE, v) }
        ui.addSwitch(
            beh, "قفل مكانها", "عشان متتحركش بالغلط",
            prefs.getBoolean(Keys.LOCK, false)
        ) { v -> Prefs.setBool(this, Keys.LOCK, v) }
        ui.addSwitch(
            beh, "تفتكر آخر مكان", null,
            prefs.getBoolean(Keys.REMEMBER, true)
        ) { v -> Prefs.setBool(this, Keys.REMEMBER, v) }
        ui.addSwitch(
            beh, "ضغطتين سريعتين = تراجع عدّة", "بيبطّأ العد السريع شوية",
            prefs.getBoolean(Keys.UNDO2, false)
        ) { v -> Prefs.setBool(this, Keys.UNDO2, v) }
        ui.addChoices(
            beh, "الضغطة الطويلة", listOf("تصفير", "قائمة", "لا شيء"),
            prefs.getInt(Keys.LONG_ACTION, 0).coerceIn(0, 2)
        ) { i -> Prefs.setInt(this, Keys.LONG_ACTION, i) }
        ui.addSlider(
            beh, "مدة الضغطة الطويلة", 32,
            ((prefs.getInt(Keys.LONG_MS, 800) - 400) / 50).coerceIn(0, 32),
            { p -> (400 + p * 50).toString() + " ms" }
        ) { p -> Prefs.setInt(this, Keys.LONG_MS, 400 + p * 50) }
        root.addView(beh, ui.lp(12))
    }

    // ------------------------------------------------------------- auto-hide

    private fun buildHide(root: LinearLayout) {
        val hide = ui.card()
        hide.addView(ui.section("الإخفاء التلقائي"))

        val ut = ui.note(usageStatus())
        ut.textSize = 13f
        usageText = ut
        hide.addView(ut, ui.lp(8))

        val grant = ui.btn("فتح صلاحية الوصول لاستخدام التطبيقات", 1)
        grant.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        hide.addView(grant, ui.lp(8, ui.dp(48)))

        ui.addSwitch(
            hide, "إخفاء مؤقت الآن", "ترجع تظهر لما تقفله أو من الإشعار",
            prefs.getBoolean(Keys.PAUSED, false)
        ) { v -> Prefs.setBool(this, Keys.PAUSED, v) }
        ui.addSwitch(
            hide, "تختفي في الألعاب", "بتتعرف على الألعاب تلقائياً (بعض الألعاب ممكن متتعرفش)",
            prefs.getBoolean(Keys.HIDE_GAMES, true)
        ) { v -> Prefs.setBool(this, Keys.HIDE_GAMES, v) }
        ui.addSwitch(
            hide, "تختفي لما تتقفل الشاشة", null,
            prefs.getBoolean(Keys.HIDE_LOCK, true)
        ) { v -> Prefs.setBool(this, Keys.HIDE_LOCK, v) }
        ui.addSwitch(
            hide, "تختفي في الوضع العرضي", "لما الموبايل يبقى مقلوب بالعرض",
            prefs.getBoolean(Keys.HIDE_LAND, false)
        ) { v -> Prefs.setBool(this, Keys.HIDE_LAND, v) }
        ui.addSwitch(
            hide, "تختفي في الشاشة الكاملة (تجريبي)", "أي تطبيق أو فيديو مخبّي شريط الحالة",
            prefs.getBoolean(Keys.HIDE_FULL, false)
        ) { v -> Prefs.setBool(this, Keys.HIDE_FULL, v) }

        hide.addView(pickerButton("تطبيقات تختفي فيها", Keys.HIDE_APPS), ui.lp(14, ui.dp(48)))

        ui.addSwitch(
            hide, "العكس: تظهر في تطبيقات محددة بس", "لما تفعّله بتختفي في أي تطبيق مش في القائمة",
            prefs.getBoolean(Keys.SHOW_ONLY, false)
        ) { v -> Prefs.setBool(this, Keys.SHOW_ONLY, v) }
        hide.addView(pickerButton("تطبيقات تظهر فيها بس", Keys.SHOW_APPS), ui.lp(8, ui.dp(48)))
        root.addView(hide, ui.lp(12))
    }

    private fun pickerButton(title: String, key: String): Button {
        val b = ui.btn("", 1)

        fun refresh() {
            b.text = title + " (" + Prefs.getSet(this, key).size + ")"
        }

        refresh()
        b.setOnClickListener {
            pickApps(title, key) { refresh() }
        }
        return b
    }

    private fun pickApps(title: String, key: String, onSaved: () -> Unit) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN)
        intent.addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = pm.queryIntentActivities(intent, 0)

        val seen = HashSet<String>()
        val items = ArrayList<Pair<String, String>>()
        for (ri in infos) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName) continue
            if (!seen.add(pkg)) continue
            items.add(Pair(ri.loadLabel(pm).toString(), pkg))
        }
        items.sortBy { it.first.lowercase() }

        val chosen = HashSet<String>(Prefs.getSet(this, key))
        val labels = Array(items.size) { items[it].first }
        val checked = BooleanArray(items.size) { chosen.contains(items[it].second) }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                if (isChecked) {
                    chosen.add(items[which].second)
                } else {
                    chosen.remove(items[which].second)
                }
            }
            .setPositiveButton("حفظ") { _, _ ->
                Prefs.setSet(this, key, chosen)
                onSaved()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    // ------------------------------------------------------ spoken reminder

    private fun buildReminder(root: LinearLayout) {
        val rem = ui.card()
        rem.addView(ui.section("الذكر الصوتي المتكرر"))
        rem.addView(
            ui.note("بيقرأ الذكر بصوت كل فترة تحددها، حتى لو الشاشة مقفولة (لو فعّلت الخيار تحت)"),
            ui.lp(4)
        )

        ui.addSwitch(
            rem, "تشغيل التذكير الصوتي", null,
            prefs.getBoolean(Keys.R_ON, false)
        ) { v -> Prefs.setBool(this, Keys.R_ON, v) }

        val dh = ui.btn("", 1)
        dhikrBtn = dh
        refreshDhikrBtn()
        dh.setOnClickListener { pickDhikr() }
        rem.addView(dh, ui.lp(12, ui.dp(48)))

        ui.addSlider(
            rem, "يتكرر كل", 59,
            (prefs.getInt(Keys.R_MIN, 5) - 1).coerceIn(0, 59),
            { p -> (1 + p).toString() + " دقيقة" }
        ) { p -> Prefs.setInt(this, Keys.R_MIN, 1 + p) }
        ui.addSlider(
            rem, "عدد مرات القراءة في كل مرة", 9,
            (prefs.getInt(Keys.R_REPEAT, 1) - 1).coerceIn(0, 9),
            { p -> (1 + p).toString() }
        ) { p -> Prefs.setInt(this, Keys.R_REPEAT, 1 + p) }

        ui.addChoices(
            rem, "نوع الصوت", listOf("قراءة بصوت", "نغمة", "الاتنين"),
            prefs.getInt(Keys.R_MODE, 0).coerceIn(0, 2)
        ) { i -> Prefs.setInt(this, Keys.R_MODE, i) }

        ui.addSlider(
            rem, "قوة الصوت", 90,
            (prefs.getInt(Keys.R_VOL, 90) - 10).coerceIn(0, 90),
            { p -> (10 + p).toString() + "%" }
        ) { p -> Prefs.setInt(this, Keys.R_VOL, 10 + p) }
        ui.addSlider(
            rem, "سرعة القراءة", 100,
            (prefs.getInt(Keys.R_RATE, 90) - 50).coerceIn(0, 100),
            { p -> (50 + p).toString() + "%" }
        ) { p -> Prefs.setInt(this, Keys.R_RATE, 50 + p) }

        ui.addSwitch(
            rem, "يشتغل والشاشة مقفولة", "بيستهلك بطارية أكتر شوية",
            prefs.getBoolean(Keys.R_SCREEN, false)
        ) { v -> Prefs.setBool(this, Keys.R_SCREEN, v) }
        ui.addSwitch(
            rem, "يسكت لما الدايرة تختفي", "في الألعاب والتطبيقات اللي اخترتها",
            prefs.getBoolean(Keys.R_QUIET, true)
        ) { v -> Prefs.setBool(this, Keys.R_QUIET, v) }
        ui.addSwitch(
            rem, "يزوّد العداد تلقائياً", "كل قراءة بتتحسب على العداد",
            prefs.getBoolean(Keys.R_AUTO, false)
        ) { v -> Prefs.setBool(this, Keys.R_AUTO, v) }
        ui.addSwitch(
            rem, "ساعات محددة بس", "برة الساعات دي مفيش صوت",
            prefs.getBoolean(Keys.R_WIN, false)
        ) { v -> Prefs.setBool(this, Keys.R_WIN, v) }
        ui.addSlider(
            rem, "من الساعة", 23,
            prefs.getInt(Keys.R_FROM, 8).coerceIn(0, 23),
            { p -> p.toString() + ":00" }
        ) { p -> Prefs.setInt(this, Keys.R_FROM, p) }
        ui.addSlider(
            rem, "إلى الساعة", 23,
            prefs.getInt(Keys.R_TO, 22).coerceIn(0, 23),
            { p -> p.toString() + ":00" }
        ) { p -> Prefs.setInt(this, Keys.R_TO, p) }

        val test = ui.btn("جرّب الصوت الآن", 0)
        test.setOnClickListener { testSpeak() }
        rem.addView(test, ui.lp(16, ui.dp(48)))

        val ttsSet = ui.btn("إعدادات محرك النطق (لتحميل الصوت العربي)", 1)
        ttsSet.setOnClickListener {
            try {
                startActivity(Intent("com.android.settings.TTS_SETTINGS"))
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (x: Exception) {
                }
            }
        }
        rem.addView(ttsSet, ui.lp(8, ui.dp(48)))

        val battery = ui.btn("إيقاف توفير البطارية للتطبيق", 1)
        battery.setOnClickListener {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (e: Exception) {
            }
        }
        rem.addView(battery, ui.lp(8, ui.dp(48)))

        root.addView(rem, ui.lp(12))
    }

    private fun pickDhikr() {
        val n = Cfg.dhikrs.size
        val names = Array(n + 1) { i ->
            if (i < n) Cfg.dhikrs[i].second else "ذكر مخصص…"
        }
        AlertDialog.Builder(this)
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

    private fun setDhikr(text: String, label: String) {
        prefs.edit().putString(Keys.R_TEXT, text).putString(Keys.LABEL, label).apply()
        refreshDhikrBtn()
        refreshPreview()
    }

    private fun customDhikr() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4))
        val e1 = EditText(this)
        e1.hint = "نص الذكر (اللي يتقال بالصوت)"
        e1.setText(prefs.getString(Keys.R_TEXT, Cfg.DEFAULT_TEXT))
        val e2 = EditText(this)
        e2.hint = "اسم قصير يظهر على الدايرة"
        e2.setText(prefs.getString(Keys.LABEL, Cfg.DEFAULT_LABEL))
        box.addView(e1)
        box.addView(e2)
        AlertDialog.Builder(this)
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

    private fun testSpeak() {
        val text = prefs.getString(Keys.R_TEXT, Cfg.DEFAULT_TEXT) ?: Cfg.DEFAULT_TEXT
        val old = testTts
        if (old != null) {
            old.stop()
            old.shutdown()
        }
        testTts = TextToSpeech(applicationContext) { status ->
            val t = testTts
            if (status != TextToSpeech.SUCCESS || t == null) {
                Toast.makeText(this, "محرك النطق مش شغال على الموبايل", Toast.LENGTH_LONG).show()
            } else {
                val r = t.setLanguage(Locale("ar"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Toast.makeText(
                        this,
                        "صوت اللغة العربية مش متاح، نزّله من إعدادات محرك النطق",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val b = Bundle()
                    b.putFloat(
                        TextToSpeech.Engine.KEY_PARAM_VOLUME,
                        prefs.getInt(Keys.R_VOL, 90) / 100f
                    )
                    t.setSpeechRate(prefs.getInt(Keys.R_RATE, 90) / 100f)
                    t.speak(text, TextToSpeech.QUEUE_FLUSH, b, "test")
                }
            }
        }
    }

    // --------------------------------------------------------------- actions

    private fun buildActions(root: LinearLayout) {
        val start = ui.btn("تشغيل الدايرة", 0)
        start.setOnClickListener {
            try {
                startOverlay()
            } catch (e: Throwable) {
                showCrash(Log.getStackTraceString(e))
            }
        }
        root.addView(start, ui.lp(20, ui.dp(54)))

        val stop = ui.btn("إيقاف الدايرة", 1)
        stop.setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
        }
        root.addView(stop, ui.lp(10, ui.dp(54)))

        val reset = ui.btn("تصفير العداد", 2)
        reset.setOnClickListener {
            prefs.edit().putInt(Keys.COUNT, 0).apply()
            refreshPreview()
        }
        root.addView(reset, ui.lp(10, ui.dp(54)))
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
        val i = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }
}
