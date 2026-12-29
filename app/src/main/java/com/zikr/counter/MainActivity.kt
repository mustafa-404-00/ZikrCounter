package com.zikr.counter

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    lateinit var ui: Ui
    lateinit var prefs: SharedPreferences
    private lateinit var crashPrefs: SharedPreferences
    private lateinit var content: FrameLayout
    private val navPills = ArrayList<View>()
    private val navIcons = ArrayList<IconView>()
    private val navLabels = ArrayList<TextView>()
    private val cache = HashMap<Int, View>()
    private val previews = ArrayList<TextView>()
    var usageText: TextView? = null
    var homeHook: (() -> Unit)? = null
    private var subView: View? = null
    private var skyView: PrayerSkyView? = null
    private var companion: CompanionOverlay? = null
    private var dhikrBtn: FrameLayout? = null
    private var dhikrIcon: IconView? = null
    private var dhikrLabel: TextView? = null
    private val dhikrHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val dhikrTick = object : Runnable {
        override fun run() {
            paintDhikrBtn()
            dhikrHandler.postDelayed(this, 1000)
        }
    }
    private var lastCount = -1
    private val countListener =
        SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == Keys.COUNT) {
                val v = sp.getInt(Keys.COUNT, 0)
                val sky = skyView
                if (sky != null && lastCount >= 0 && v > lastCount && sky.width > 0) {
                    sky.burst(
                        sky.width * (0.3f + Math.random().toFloat() * 0.4f),
                        sky.height * 0.42f
                    )
                }
                lastCount = v
            }
        }

    /** Golden star burst from the centre of a tapped card (Prayer Sky theme). */
    fun skyBurstFrom(v: View) {
        val sky = skyView ?: return
        val loc = IntArray(2); v.getLocationOnScreen(loc)
        val sloc = IntArray(2); sky.getLocationOnScreen(sloc)
        sky.burst(
            (loc[0] - sloc[0] + v.width / 2).toFloat(),
            (loc[1] - sloc[1] + v.height / 2).toFloat()
        )
    }
    private var current = 0

    private val tabs = arrayOf("الرئيسية", "الدايرة", "الأهداف", "الذكر", "الإعدادات")
    private val tabIcons = arrayOf(Icons.HOME, Icons.TARGET, Icons.CHECK, Icons.WAVE, Icons.GEAR)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            Counters.ensure(this)
            ensureFont()
            ui = Ui(this)
            buildShell(savedInstanceState?.getInt("page", 0) ?: 0)
            if (prefs.getBoolean(Keys.R_ON, false)) syncReminder()
        } catch (e: Throwable) {
            showCrash(Log.getStackTraceString(e))
        }
    }

    private fun ensureFont() {
        if (Fonts.custom(this) != null) return
        val idx = prefs.getInt(Keys.UI_FONT, 0)
        if (idx < 0 || idx >= Fonts.pairs.size) return
        if (Fonts.isReady(this, idx)) return
        if (prefs.getBoolean(Keys.FONT_TRIED, false)) return
        prefs.edit().putBoolean(Keys.FONT_TRIED, true).apply()
        Fonts.download(this, idx) { ok ->
            if (ok) runOnUiThread { recreate() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", current)
    }

    override fun onResume() {
        super.onResume()
        companion?.onForeground()
        companion?.refresh(userTapped = false)
        val t = usageText
        if (t != null) t.text = usageStatus()
        val h = homeHook
        if (h != null) h()
        // Every return to the app re-syncs both schedules from the single
        // saved state, so a killed service or a permission change heals.
        if (::prefs.isInitialized) {
            if (prefs.getBoolean(AK.ON, false)) AdhanService.sync(this)
            if (prefs.getBoolean(Keys.R_ON, false)) syncReminder()
        }
        dhikrHandler.removeCallbacks(dhikrTick)
        dhikrHandler.post(dhikrTick)
    }

    override fun onPause() {
        // Companion goes completely silent/still outside the app;
        // adhan and voice reminder services are unaffected.
        companion?.onBackground()
        dhikrHandler.removeCallbacks(dhikrTick)
        super.onPause()
    }

    override fun onStop() {
        companion?.onBackground()
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (subView != null) {
            closeSub()
        } else {
            super.onBackPressed()
        }
    }

    fun usageStatus(): String {
        return if (hasUsageAccess(this)) {
            "✅ صلاحية الوصول لاستخدام التطبيقات مفعّلة"
        } else {
            "⚠️ الإخفاء حسب التطبيق وفي الألعاب محتاج تفعّل صلاحية الوصول لاستخدام التطبيقات"
        }
    }

    private fun showCrash(log: String) {
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad, pad, pad)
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

    @Suppress("DEPRECATION")
    private fun applyChrome() {
        val pal = ui.pal
        window.statusBarColor = pal.bg
        window.navigationBarColor = pal.card
        var f = 0
        if (!ui.dark) {
            f = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= 26) {
                f = f or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        }
        window.decorView.systemUiVisibility = f
    }

    private fun buildShell(start: Int) {
        val pal = ui.pal
        applyChrome()

        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root: View
        if (ui.living == 1) {
            val frame = FrameLayout(this)
            val sky = PrayerSkyView(this)
            skyView = sky
            frame.addView(
                sky,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            frame.addView(
                column,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            lastCount = prefs.getInt(Keys.COUNT, 0)
            prefs.registerOnSharedPreferenceChangeListener(countListener)
            root = frame
        } else {
            column.setBackgroundColor(pal.bg)
            root = column
        }

        content = FrameLayout(this)
        column.addView(
            content,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(pal.card)
        nav.elevation = ui.dp(8).toFloat()
        nav.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))

        for (i in tabs.indices) {
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER_HORIZONTAL

            val wrap = FrameLayout(this)
            val pill = View(this)
            val iv = ui.ic(tabIcons[i], pal.sub)
            val pillW = if (ui.elderly) 64 else 54
            val pillH = if (ui.elderly) 40 else 32
            val iconS = if (ui.elderly) 28 else 22
            wrap.addView(pill, FrameLayout.LayoutParams(ui.dp(pillW), ui.dp(pillH), Gravity.CENTER))
            wrap.addView(iv, FrameLayout.LayoutParams(ui.dp(iconS), ui.dp(iconS), Gravity.CENTER))
            item.addView(wrap, LinearLayout.LayoutParams(ui.dp(pillW), ui.dp(pillH)))

            val lb = ui.tv(tabs[i], 11f, pal.sub, false)
            lb.gravity = Gravity.CENTER
            item.addView(lb, ui.lp(3))

            item.setOnClickListener { select(i) }
            nav.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            navPills.add(pill)
            navIcons.add(iv)
            navLabels.add(lb)
        }
        column.addView(
            nav,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Companion layer on top (avatar at top centre, no frame). The app
        // layout underneath is untouched; switching it off removes it fully.
        val outer = FrameLayout(this)
        outer.addView(
            root,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val comp = CompanionOverlay(this)
        companion = comp
        outer.addView(comp.root)
        outer.addView(buildDhikrBtn())
        outer.addView(buildSplash())
        setContentView(outer)
        select(start.coerceIn(0, tabs.size - 1))
        comp.refresh(userTapped = false)
    }

    /**
     * Elegant opening face: app icon + «يقين», ~1.15s, then a smooth fade
     * into home. Purely visual — adhan/dhikr sync already ran in onCreate.
     */
    private fun buildSplash(): View {
        val pal = ui.pal
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        val g = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(pal.bg, pal.card)
        )
        box.background = g
        box.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )
        val iconId = resources.getIdentifier("yaqeen_icon", "mipmap", packageName)
        if (iconId != 0) {
            val iv = android.widget.ImageView(this)
            iv.setImageResource(iconId)
            iv.elevation = ui.dp(12).toFloat()
            box.addView(iv, LinearLayout.LayoutParams(ui.dp(132), ui.dp(132)))
        }
        val name = ui.tv("يقين", 44f, pal.text, true)
        name.gravity = Gravity.CENTER
        box.addView(name, ui.lp(22))
        val line = View(this)
        line.background = ui.round(pal.gold, 999)
        val llp = LinearLayout.LayoutParams(ui.dp(72), ui.dp(4))
        llp.topMargin = ui.dp(12)
        llp.gravity = Gravity.CENTER_HORIZONTAL
        box.addView(line, llp)
        val tag = ui.tv("رفيقك اليومي للذكر والصلاة", 15f, pal.sub, false)
        tag.gravity = Gravity.CENTER
        box.addView(tag, ui.lp(14))
        box.alpha = 0f
        box.scaleX = 0.98f
        box.scaleY = 0.98f
        box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(380).start()
        box.postDelayed({
            box.animate().alpha(0f).setDuration(350).withEndAction {
                (box.parent as? ViewGroup)?.removeView(box)
            }.start()
        }, 1150)
        return box
    }

    private fun select(i: Int) {
        current = i
        subView = null
        for (k in navPills.indices) {
            val sel = k == i
            navPills[k].background = if (sel) ui.round(ui.withAlpha(ui.pal.accent, 45), 16) else null
            navIcons[k].setTint(if (sel) ui.pal.accent else ui.pal.sub)
            navLabels[k].setTextColor(if (sel) ui.pal.accent else ui.pal.sub)
        }
        showPage(i)
        companion?.onTab(i)
    }

    private fun pageView(i: Int): View {
        val cached = cache[i]
        if (cached != null && i != 0 && i != 2) return cached
        val v: View = when (i) {
            0 -> HomePage.build(this)
            1 -> {
                val sv = CirclePage.build(this)
                if (sv is ViewGroup) {
                    val r = sv.getChildAt(0)
                    if (r is LinearLayout) ExtraCircle.addTo(this, r)
                }
                sv
            }
            2 -> GoalsPage.build(this)
            3 -> SoundPage.build(this)
            else -> SettingsPage.build(this)
        }
        cache[i] = v
        return v
    }

    private fun showView(v: View) {
        val parent = v.parent
        if (parent is ViewGroup) parent.removeView(v)
        content.removeAllViews()
        content.addView(
            v,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        v.alpha = 0f
        v.translationY = ui.dp(12).toFloat()
        v.animate().alpha(1f).translationY(0f).setDuration(220).start()
        refreshPreviews()
    }

    private fun showPage(i: Int) {
        showView(pageView(i))
    }

    fun openSub(v: View) {
        subView = v
        showView(v)
    }

    fun closeSub() {
        subView = null
        showPage(current)
    }

    /** Open a main tab (used by the companion's quick actions). */
    fun openTab(i: Int) = select(i.coerceIn(0, tabs.size - 1))

    fun companionRebuild() = companion?.rebuild()
    fun companionRefresh() = companion?.refresh(userTapped = false)

    fun registerPreview(tv: TextView) {
        previews.add(tv)
    }

    fun refreshPreviews() {
        for (tv in previews) {
            if (!tv.isAttachedToWindow) continue
            val lp = tv.layoutParams
            if (lp != null) {
                lp.width = Cfg.widthPx(prefs, ui.d)
                lp.height = Cfg.heightPx(prefs, ui.d)
                tv.layoutParams = lp
            }
            Fx2.style(tv, prefs, ui.d)
            Fx.render(tv, prefs.getInt(Keys.COUNT, 0), prefs)
        }
        WidgetProvider.refresh(this)
    }

    fun startOverlay() {
        try {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            }
            askNotifications()
            val i = Intent(this, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } catch (e: Throwable) {
            showCrash(Log.getStackTraceString(e))
        }
    }

    fun stopOverlay() {
        stopService(Intent(this, OverlayService::class.java))
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    /**
     * THE dhikr switch for the whole app: one fixed icon, tap = on
     * (plays now, then repeats), tap again = off immediately.
     */
    private fun buildDhikrBtn(): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val btn = FrameLayout(this)
        btn.elevation = ui.dp(10).toFloat()
        val iv = ui.ic(Icons.WAVE, ui.pal.onAccent)
        btn.addView(iv, FrameLayout.LayoutParams(ui.dp(30), ui.dp(30), Gravity.CENTER))
        btn.setOnClickListener { toggleDhikr() }
        ui.ripple(btn)
        dhikrBtn = btn
        dhikrIcon = iv
        row.addView(btn, LinearLayout.LayoutParams(ui.dp(60), ui.dp(60)))
        val lab = ui.tv("", 12.5f, ui.pal.text, true)
        lab.background = ui.round(ui.pal.card, 14)
        lab.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
        lab.elevation = ui.dp(6).toFloat()
        dhikrLabel = lab
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.marginStart = ui.dp(8)
        row.addView(lab, lp)
        val fl = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.START
        )
        fl.marginStart = ui.dp(14)
        fl.bottomMargin = ui.dp(92)
        row.layoutParams = fl
        paintDhikrBtn()
        return row
    }

    fun paintDhikrBtn() {
        val btn = dhikrBtn ?: return
        if (!::prefs.isInitialized) return
        val on = prefs.getBoolean(Keys.R_ON, false)
        val g = android.graphics.drawable.GradientDrawable()
        g.shape = android.graphics.drawable.GradientDrawable.OVAL
        g.setColor(if (on) ui.pal.accent else ui.pal.chip)
        btn.background = g
        dhikrIcon?.setTint(if (on) ui.pal.onAccent else ui.pal.sub)
        dhikrLabel?.text = Reliability.nextDhikrText(this)
        dhikrLabel?.visibility = if (on) View.VISIBLE else View.GONE
    }

    fun toggleDhikr() {
        val on = !prefs.getBoolean(Keys.R_ON, false)
        if (on && Sounds.list(this).isEmpty()) {
            Toast.makeText(this, "ضيف ملف صوتي الأول من صفحة الذكر", Toast.LENGTH_LONG).show()
            select(3)
            return
        }
        setReminder(on)
        Toast.makeText(
            this,
            if (on) "الذكر اشتغل — وكل " + prefs.getInt(Keys.R_MIN, 5) + " دقيقة هيتكرر"
            else "الذكر اتقفل",
            Toast.LENGTH_SHORT
        ).show()
        paintDhikrBtn()
    }

    fun setReminder(on: Boolean) {
        prefs.edit().putBoolean(Keys.R_ON, on).apply()
        if (on) askNotifications()
        syncReminder()
        if (on) {
            // Immediate feedback: play now, the interval counts from here.
            try {
                val i = Intent(this, ReminderService::class.java)
                i.action = "PLAY"
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            } catch (e: Exception) {
            }
        }
        paintDhikrBtn()
    }

    fun syncReminder() {
        try {
            val i = Intent(this, ReminderService::class.java)
            if (prefs.getBoolean(Keys.R_ON, false)) {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            } else {
                stopService(i)
            }
        } catch (e: Exception) {
        }
    }

    fun pickFile(code: Int, mime: String) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = mime
        startActivityForResult(i, code)
    }

    fun exportBackup() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "application/json"
        i.putExtra(Intent.EXTRA_TITLE, "zikr-backup.json")
        startActivityForResult(i, 103)
    }

    fun importBackup() {
        pickFile(104, "*/*")
    }

    private fun copyUri(uri: Uri, dest: File): Boolean {
        return try {
            val ins = contentResolver.openInputStream(uri)
            if (ins == null) {
                false
            } else {
                val out = FileOutputStream(dest)
                ins.copyTo(out)
                out.close()
                ins.close()
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        val uri = data.data ?: return
        if (requestCode == 102) {
            if (copyUri(uri, Fonts.uiFile(this))) {
                Toast.makeText(this, "تم تغيير الخط", Toast.LENGTH_SHORT).show()
                recreate()
            } else {
                Toast.makeText(this, "مقدرتش أقرأ الملف", Toast.LENGTH_LONG).show()
            }
        } else if (requestCode == 101) {
            val ok = Sounds.add(this, uri)
            val msg = if (ok) "تمت إضافة الصوت" else "مقدرتش أضيف الملف"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            if (ok) recreate()
        } else if (requestCode == 103) {
            val ok = try {
                val os = contentResolver.openOutputStream(uri)
                if (os == null) {
                    false
                } else {
                    os.write(Backup.toJson(this).toByteArray())
                    os.close()
                    true
                }
            } catch (e: Exception) {
                false
            }
            Toast.makeText(
                this, if (ok) "تم حفظ النسخة" else "مقدرتش أحفظ النسخة", Toast.LENGTH_SHORT
            ).show()
        } else if (requestCode == 104) {
            val text = try {
                val ins = contentResolver.openInputStream(uri)
                if (ins == null) null else ins.bufferedReader().use { it.readText() }
            } catch (e: Exception) {
                null
            }
            if (text != null && Backup.restore(this, text)) {
                Toast.makeText(this, "تم الاسترجاع", Toast.LENGTH_SHORT).show()
                recreate()
            } else {
                Toast.makeText(this, "الملف مش نسخة صالحة", Toast.LENGTH_LONG).show()
            }
        } else if (requestCode == 105) {
            if (ImageBg.save(this, uri)) {
                Prefs.setBool(this, K3.BG_IMG, true)
                Toast.makeText(this, "تم تطبيق الصورة", Toast.LENGTH_SHORT).show()
                recreate()
            } else {
                Toast.makeText(this, "مقدرتش أقرأ الصورة", Toast.LENGTH_LONG).show()
            }
        } else if (requestCode == 108) {
            val ok = AdhanSounds.addUri(this, uri)
            val msg = if (ok) "تمت إضافة الأذان" else "مقدرتش أضيف الملف"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            if (ok) AdhanPage.refresh(this)
        }
    }
}
