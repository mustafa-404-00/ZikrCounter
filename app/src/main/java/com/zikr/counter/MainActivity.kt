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
    private val navItems = ArrayList<LinearLayout>()
    private val cache = HashMap<Int, View>()
    private val previews = ArrayList<TextView>()
    var usageText: TextView? = null
    private var current = 0

    private val tabs = arrayOf("الرئيسية", "الدايرة", "السلوك", "الذكر", "المظهر")
    private val icons = arrayOf("🏠", "⭕", "⚙️", "🔔", "🎨")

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
            ui = Ui(this)
            buildShell(savedInstanceState?.getInt("page", 0) ?: 0)
        } catch (e: Throwable) {
            showCrash(Log.getStackTraceString(e))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", current)
    }

    override fun onResume() {
        super.onResume()
        val t = usageText
        if (t != null) t.text = usageStatus()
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

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(pal.bg)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL

        content = FrameLayout(this)
        root.addView(
            content,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val line = View(this)
        line.setBackgroundColor(pal.line)
        root.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))

        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(pal.card)
        nav.setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(2))
        for (i in tabs.indices) {
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER
            item.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))
            val ic = TextView(this)
            ic.text = icons[i]
            ic.textSize = 20f
            ic.gravity = Gravity.CENTER
            val lb = ui.tv(tabs[i], 11.5f, pal.sub, false)
            lb.gravity = Gravity.CENTER
            item.addView(ic)
            item.addView(lb)
            item.setOnClickListener { select(i) }
            ui.ripple(item)
            val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            p.setMargins(ui.dp(3), ui.dp(4), ui.dp(3), ui.dp(4))
            nav.addView(item, p)
            navItems.add(item)
        }
        root.addView(
            nav,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)
        select(start.coerceIn(0, tabs.size - 1))
    }

    private fun select(i: Int) {
        current = i
        for (k in navItems.indices) {
            val sel = k == i
            val nv = navItems[k]
            nv.background = if (sel) ui.round(ui.withAlpha(ui.pal.accent, 40), 16) else null
            (nv.getChildAt(1) as TextView).setTextColor(if (sel) ui.pal.accent else ui.pal.sub)
            nv.getChildAt(0).animate()
                .scaleX(if (sel) 1.2f else 1f)
                .scaleY(if (sel) 1.2f else 1f)
                .setDuration(160)
                .start()
        }
        showPage(i)
    }

    private fun pageView(i: Int): View {
        val cached = cache[i]
        if (cached != null && i != 0) return cached
        val v: View = when (i) {
            0 -> HomePage.build(this)
            1 -> LookPage.build(this)
            2 -> BehaviorPage.build(this)
            3 -> DhikrPage.build(this)
            else -> ThemePage.build(this)
        }
        cache[i] = v
        return v
    }

    private fun showPage(i: Int) {
        val v = pageView(i)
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
            Cfg.render(tv, prefs.getInt(Keys.COUNT, 0), prefs)
            Cfg.style(tv, prefs, ui.d)
        }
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
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
            }
            val i = Intent(this, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } catch (e: Throwable) {
            showCrash(Log.getStackTraceString(e))
        }
    }

    fun stopOverlay() {
        stopService(Intent(this, OverlayService::class.java))
    }

    fun pickFile(code: Int, mime: String) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = mime
        startActivityForResult(i, code)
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
        }
    }
}
