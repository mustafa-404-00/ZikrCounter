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
    private var livingView: LivingThemeView? = null
    private var countListenerOn = false
    private var companion: CompanionOverlay? = null
    private val dhikrHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val dhikrTick = object : Runnable {
        override fun run() {
            dhikrHandler.postDelayed(this, 1000)
        }
    }
    private var lastCount = -1
    private val countListener =
        SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == Keys.COUNT) {
                val v = sp.getInt(Keys.COUNT, 0)
                if (lastCount >= 0 && v > lastCount) {
                    val sky = skyView
                    if (sky != null && sky.width > 0) {
                        sky.burst(
                            sky.width * (0.3f + Math.random().toFloat() * 0.4f),
                            sky.height * 0.42f
                        )
                    }
                    val liv = livingView
                    if (liv != null && liv.width > 0) {
                        liv.burst(
                            liv.width * (0.3f + Math.random().toFloat() * 0.4f),
                            liv.height * 0.42f
                        )
                    }
                }
                lastCount = v
            }
        }

    /** Golden star burst from the centre of a tapped card (Prayer Sky theme). */
    fun skyBurstFrom(v: View) {
        val loc = IntArray(2); v.getLocationOnScreen(loc)
        val sky = skyView
        if (sky != null) {
            val sloc = IntArray(2); sky.getLocationOnScreen(sloc)
            sky.burst(
                (loc[0] - sloc[0] + v.width / 2).toFloat(),
                (loc[1] - sloc[1] + v.height / 2).toFloat()
            )
        }
        val liv = livingView
        if (liv != null) {
            val lloc = IntArray(2); liv.getLocationOnScreen(lloc)
            liv.burst(
                (loc[0] - lloc[0] + v.width / 2).toFloat(),
                (loc[1] - lloc[1] + v.height / 2).toFloat()
            )
        }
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
            buildShell(savedInstanceState?.getInt("page", 0) ?: 0, true)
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

    /**
     * Rebuild the whole shell with the new appearance WITHOUT leaving
     * the current tab and WITHOUT the splash: tapping a theme applies
     * it right where the user stands. (recreate() replayed the splash
     * and felt like being thrown out to the home page.)
     */
    fun refreshAppearance() {
        val stay = current
        val scrollY = (content.getChildAt(0) as? android.widget.ScrollView)?.scrollY ?: 0
        ui = Ui(this)
        cache.clear()
        navPills.clear(); navIcons.clear(); navLabels.clear()
        previews.clear()
        livingView = null; skyView = null
        buildShell(stay, false)
        if (scrollY > 0) {
            content.post {
                (content.getChildAt(0) as? android.widget.ScrollView)?.scrollTo(0, scrollY)
            }
        }
    }

    private fun buildShell(start: Int, splash: Boolean) {
        val pal = ui.pal
        applyChrome()

        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root: View
        if (ui.living > 0) {
            val frame = FrameLayout(this)
            val sky: View = if (ui.living == 1) {
                val sv = PrayerSkyView(this)
                skyView = sv
                sv
            } else {
                val lv = LivingThemeView(this, ui.living, ui.pal)
                livingView = lv
                lv
            }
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
            if (!countListenerOn) { prefs.registerOnSharedPreferenceChangeListener(countListener); countListenerOn = true }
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
        if (splash) outer.addView(buildSplash())
        setContentView(outer)
        select(start.coerceIn(0, tabs.size - 1))
        comp.refresh(userTapped = false)
    }

    /**
     * Opening face with a clear identity: a SOLID opaque background
     * (deep theme colour, never translucent — the old fade-in over a
     * glass card colour let the home page and companion bleed through
     * and everything overlapped), the app icon in its own tile, and
     * «يقين» under it. It blocks touches, then fades out once.
     */
    private fun buildSplash(): View {
        val pal = ui.pal
        fun solid(col: Int): Int = android.graphics.Color.rgb(
            android.graphics.Color.red(col),
            android.graphics.Color.green(col),
            android.graphics.Color.blue(col)
        )
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        val top = if (ui.dark) solid(pal.bg)
            else android.graphics.Color.parseColor("#0B2E25")
        val bottom = if (ui.dark) solid(pal.preview)
            else android.graphics.Color.parseColor("#0E4636")
        val g = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(top, bottom)
        )
        box.background = g
        box.isClickable = true
        box.isFocusable = true
        box.elevation = ui.dp(40).toFloat()
        box.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )
        val tile = FrameLayout(this)
        val tg = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(solid(pal.accent), solid(pal.accent2))
        )
        tg.cornerRadius = ui.dp(36).toFloat()
        tile.background = tg
        tile.elevation = ui.dp(12).toFloat()
        val iconId = resources.getIdentifier("yaqeen_icon", "mipmap", packageName)
        if (iconId != 0) {
            val iv = android.widget.ImageView(this)
            iv.setImageResource(iconId)
            tile.addView(
                iv,
                FrameLayout.LayoutParams(ui.dp(118), ui.dp(118), Gravity.CENTER)
            )
        }
        val tileLp = LinearLayout.LayoutParams(ui.dp(148), ui.dp(148))
        tileLp.gravity = Gravity.CENTER_HORIZONTAL
        box.addView(tile, tileLp)
        val name = ui.tv(
            "يقين", 48f,
            if (ui.dark) pal.text else android.graphics.Color.WHITE, true
        )
        name.gravity = Gravity.CENTER
        box.addView(name, ui.lp(24))
        val line = View(this)
        line.background = ui.round(pal.gold, 999)
        val llp = LinearLayout.LayoutParams(ui.dp(72), ui.dp(4))
        // clear of the dots under «يقين» (ي/ق), never touching them
        llp.topMargin = ui.dp(26)
        llp.gravity = Gravity.CENTER_HORIZONTAL
        box.addView(line, llp)
        val tag = ui.tv(
            "رفيقك اليومي للذكر والصلاة", 15f,
            if (ui.dark) pal.sub else android.graphics.Color.parseColor("#CDE8DC"),
            false
        )
        tag.gravity = Gravity.CENTER
        box.addView(tag, ui.lp(14))
        box.postDelayed({
            box.animate().alpha(0f).setDuration(280).withEndAction {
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
        companion?.setDensePage(i == 4)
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
        // Sub-pages are option-dense: the companion docks small and
        // out of the way there instead of roaming over the controls.
        companion?.setDensePage(true)
    }

    fun closeSub() {
        subView = null
        showPage(current)
        companion?.setDensePage(current == 4)
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        // The companion steps aside the moment the user touches the
        // page itself, so it can never block a control or a word.
        companion?.onUserTouch(ev)
        if (ev.action == android.view.MotionEvent.ACTION_DOWN) {
            livingView?.ripple(ev.rawX, ev.rawY)
        }
        return super.dispatchTouchEvent(ev)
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
