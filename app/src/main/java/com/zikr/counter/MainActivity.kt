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
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("crash", MODE_PRIVATE)
        val old = prefs.getString("log", null)

        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                prefs.edit().putString("log", Log.getStackTraceString(e)).commit()
            } catch (x: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }

        if (old != null) {
            showCrash(old, prefs)
            return
        }
        try {
            buildUi(prefs)
        } catch (e: Throwable) {
            showCrash(Log.getStackTraceString(e), prefs)
        }
    }

    private fun showCrash(log: String, prefs: SharedPreferences) {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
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
                prefs.edit().remove("log").apply()
                recreate()
            }
        }
        root.addView(title)
        root.addView(clear)
        root.addView(scroll)
        setContentView(root)
    }

    private fun buildUi(prefs: SharedPreferences) {
        val pad = (24 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
        }

        val info = TextView(this).apply {
            text = "عداد الأذكار العائم\n\nاضغط على الدايرة للعد\nاضغط مطولاً للتصفير\nواسحبها لأي مكان"
            textSize = 18f
            gravity = Gravity.CENTER
        }

        val start = Button(this).apply {
            text = "تشغيل الدايرة"
            setOnClickListener {
                try {
                    startOverlay()
                } catch (e: Throwable) {
                    showCrash(Log.getStackTraceString(e), prefs)
                }
            }
        }

        val stop = Button(this).apply {
            text = "إيقاف الدايرة"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
            }
        }

        root.addView(info)
        root.addView(start)
        root.addView(stop)
        setContentView(root)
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
