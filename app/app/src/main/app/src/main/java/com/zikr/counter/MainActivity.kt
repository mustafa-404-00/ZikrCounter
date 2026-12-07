package com.zikr.counter

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var crashPrefs: SharedPreferences
    private lateinit var preview: TextView
    private val swatches = ArrayList<View>()
    private var d = 1f

    private fun dp(v: Int): Int = (v * d).toInt()

    private fun c(hex: String): Int = Color.parseColor(hex)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        d = resources.displayMetrics.density
        prefs = getSharedPreferences("zikr", MODE_PRIVATE)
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

    private fun showCrash(log: String) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val title = TextView(this).apply {
            text = "سبب الكراش (صوّر الشاشة وابعتها):"
            textSize = 18f
        }
        val body = TextView(this).apply {
            text = log.take(2000)
            textSize = 12f
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(this).apply { addView(body) }
        val clear = Button(this).apply {
            text = "مسح وإعادة المحاولة"
            setOnClickListener {
                crashPrefs.edit().remove("log").apply()
                recreate()
            }
        }
        root.addView(title)
        root.addView(clear)
        root.addView(scroll)
        setContentView(root)
    }

    private fun round(hex: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(c(hex))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun lp(top: Int, h: Int = LinearLayout.LayoutParams.WRAP_CONTENT): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h)
        p.topMargin = dp(top)
        return p
    }

    private fun card(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.background = round("#FFFFFF", 16)
        l.setPadding(dp(16), dp(14), dp(16), dp(14))
        return l
    }

    private fun sliderCard(
        title: String,
        limit: Int,
        start: Int,
        fmt: (Int) -> String,
        onChange: (Int) -> Unit
    ): LinearLayout {
        val box = card()
        val label = TextView(this)
        label.text = title + ": " + fmt(start)
        label.textSize = 16f
        label.setTextColor(c("#222222"))
        val bar = SeekBar(this)
        bar.max = limit
        bar.progress = start
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                label.text = title + ": " + fmt(p)
                onChange(p)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(label)
        box.addView(bar)
        return box
    }

    private fun btn(label: String, fill: String?, textHex: String): Button {
        val b = Button(this)
        b.text = label
        b.textSize = 17f
        b.isAllCaps = false
        b.setTextColor(c(textHex))
        if (fill != null) {
            b.background = round(fill, 14)
        } else {
            val g = round("#FFFFFF", 14)
            g.setStroke(dp(2), c("#1B7F5C"))
            b.background = g
        }
        b.minimumHeight = dp(52)
        return b
    }

    private fun refreshPreview() {
        val size = prefs.getInt("size", 80)
        val alpha = prefs.getInt("alpha", 90)
        val color = prefs.getInt("color", 0).coerceIn(0, 7)
        val p = preview.layoutParams
        p.width = dp(size)
        p.height = dp(size)
        preview.layoutParams = p
        preview.text = prefs.getInt("count", 0).toString()
        Cfg.style(preview, color, alpha, d, size)

        for (i in swatches.indices) {
            val sel = i == color
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(if (i == Cfg.CLEAR) Color.WHITE else Cfg.colors[i])
            g.setStroke(dp(if (sel) 4 else 1), if (sel) c("#111111") else c("#BBBBBB"))
            swatches[i].background = g
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(24), dp(20), dp(24))

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(c("#F2F5F4"))
        scroll.addView(root)

        val title = TextView(this)
        title.text = "عداد الأذكار"
        title.textSize = 26f
        title.setTypeface(null, Typeface.BOLD)
        title.setTextColor(c("#1B7F5C"))
        title.gravity = Gravity.CENTER
        root.addView(title)

        val hint = TextView(this)
        hint.text = "اضغط على الدايرة للعد • اضغط مطولاً للتصفير • اسحبها لأي مكان"
        hint.textSize = 13f
        hint.setTextColor(c("#666666"))
        hint.gravity = Gravity.CENTER
        root.addView(hint, lp(6))

        preview = TextView(this)
        preview.gravity = Gravity.CENTER
        val previewBox = FrameLayout(this)
        previewBox.background = round("#3A3F3D", 20)
        previewBox.addView(preview, FrameLayout.LayoutParams(dp(80), dp(80), Gravity.CENTER))
        root.addView(previewBox, lp(16, dp(200)))

        root.addView(
            sliderCard("الحجم", 100, (prefs.getInt("size", 80) - 40).coerceIn(0, 100),
                { p -> (40 + p).toString() }) { p ->
                prefs.edit().putInt("size", 40 + p).apply()
                refreshPreview()
            }, lp(12)
        )

        root.addView(
            sliderCard("الشفافية", 80, (prefs.getInt("alpha", 90) - 20).coerceIn(0, 80),
                { p -> (20 + p).toString() + "%" }) { p ->
                prefs.edit().putInt("alpha", 20 + p).apply()
                refreshPreview()
            }, lp(12)
        )

        val colorCard = card()
        val colorTitle = TextView(this)
        colorTitle.text = "اللون"
        colorTitle.textSize = 16f
        colorTitle.setTextColor(c("#222222"))
        colorCard.addView(colorTitle)

        val rows = arrayOf(LinearLayout(this), LinearLayout(this))
        for (r in rows) {
            r.orientation = LinearLayout.HORIZONTAL
            r.gravity = Gravity.CENTER
            colorCard.addView(r, lp(10))
        }
        for (i in Cfg.colors.indices) {
            val sw = TextView(this)
            sw.gravity = Gravity.CENTER
            sw.textSize = 10f
            if (i == Cfg.CLEAR) {
                sw.text = "شفاف"
                sw.setTextColor(c("#444444"))
            }
            sw.setOnClickListener {
                prefs.edit().putInt("color", i).apply()
                refreshPreview()
            }
            swatches.add(sw)
            val p = LinearLayout.LayoutParams(dp(52), dp(52))
            p.setMargins(dp(6), 0, dp(6), 0)
            rows[i / 4].addView(sw, p)
        }
        root.addView(colorCard, lp(12))

        val start = btn("تشغيل الدايرة", "#1B7F5C", "#FFFFFF")
        start.setOnClickListener {
            try {
                startOverlay()
            } catch (e: Throwable) {
                showCrash(Log.getStackTraceString(e))
            }
        }
        root.addView(start, lp(20, dp(54)))

        val stop = btn("إيقاف الدايرة", null, "#1B7F5C")
        stop.setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
        }
        root.addView(stop, lp(10, dp(54)))

        val reset = btn("تصفير العداد", null, "#B33A3A")
        reset.setOnClickListener {
            prefs.edit().putInt("count", 0).apply()
            refreshPreview()
        }
        root.addView(reset, lp(10, dp(54)))

        setContentView(scroll)
        refreshPreview()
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
