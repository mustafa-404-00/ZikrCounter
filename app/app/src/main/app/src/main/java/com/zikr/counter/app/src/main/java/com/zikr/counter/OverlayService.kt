package com.zikr.counter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

object Cfg {
    val colors = intArrayOf(
        Color.parseColor("#1B7F5C"),
        Color.parseColor("#1E6FD9"),
        Color.parseColor("#D93B3B"),
        Color.parseColor("#7B4FD1"),
        Color.parseColor("#E8832A"),
        Color.parseColor("#2B2B2B"),
        Color.WHITE,
        Color.TRANSPARENT
    )
    const val WHITE = 6
    const val CLEAR = 7

    fun style(tv: TextView, colorIndex: Int, alphaPct: Int, d: Float, sizeDp: Int) {
        val idx = colorIndex.coerceIn(0, 7)
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        if (idx == CLEAR) {
            g.setColor(Color.TRANSPARENT)
            g.setStroke((3 * d).toInt(), Color.WHITE)
            tv.setTextColor(Color.WHITE)
            tv.setShadowLayer(6f, 0f, 0f, Color.BLACK)
        } else {
            g.setColor(colors[idx])
            tv.setTextColor(if (idx == WHITE) Color.parseColor("#222222") else Color.WHITE)
            tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
        tv.background = g
        tv.alpha = alphaPct / 100f
        tv.textSize = sizeDp * 0.28f
    }
}

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private var circle: TextView? = null
    private lateinit var params: WindowManager.LayoutParams
    private var count = 0
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("zikr", MODE_PRIVATE)
        count = prefs.getInt("count", 0)
        startAsForeground()
        createCircle()

        val l = object : SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
                val tv = circle
                if (tv == null) return
                if (key == "count") {
                    count = prefs.getInt("count", 0)
                    tv.text = count.toString()
                } else if (key == "size" || key == "alpha" || key == "color") {
                    applySettings()
                }
            }
        }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)
    }

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val builder: Notification.Builder
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("zikr", "Counter", NotificationManager.IMPORTANCE_LOW)
            )
            builder = Notification.Builder(this, "zikr")
        } else {
            builder = Notification.Builder(this)
        }
        val n = builder
            .setContentTitle("عداد الأذكار شغال")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun applySettings() {
        val tv = circle ?: return
        val d = resources.displayMetrics.density
        val size = prefs.getInt("size", 80)
        params.width = (size * d).toInt()
        params.height = (size * d).toInt()
        Cfg.style(tv, prefs.getInt("color", 0), prefs.getInt("alpha", 90), d, size)
        wm.updateViewLayout(tv, params)
    }

    private fun createCircle() {
        val d = resources.displayMetrics.density
        val size = prefs.getInt("size", 80)
        val px = (size * d).toInt()

        val tv = TextView(this).apply {
            text = count.toString()
            gravity = Gravity.CENTER
        }
        Cfg.style(tv, prefs.getInt("color", 0), prefs.getInt("alpha", 90), d, size)

        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        params = WindowManager.LayoutParams(
            px, px, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 100
        params.y = 300

        val handler = Handler(Looper.getMainLooper())
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var wasLong = false

        val longPress = Runnable {
            if (!moved) {
                wasLong = true
                count = 0
                save()
                tv.text = "0"
                vibrate(150)
            }
        }

        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = e.rawX
                    touchY = e.rawY
                    moved = false
                    wasLong = false
                    handler.postDelayed(longPress, 800)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - touchX).toInt()
                    val dy = (e.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        handler.removeCallbacks(longPress)
                    }
                    if (moved) {
                        params.x = startX + dx
                        params.y = startY + dy
                        wm.updateViewLayout(tv, params)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPress)
                    if (!moved && !wasLong) {
                        count++
                        save()
                        tv.text = count.toString()
                        vibrate(30)
                    }
                }
            }
            true
        }

        circle = tv
        wm.addView(tv, params)
    }

    private fun save() {
        prefs.edit().putInt("count", count).apply()
    }

    @Suppress("DEPRECATION")
    private fun vibrate(ms: Long) {
        if (Build.VERSION.SDK_INT >= 31) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(
                VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(ms)
            }
        }
    }

    override fun onDestroy() {
        listener?.let { prefs.unregisterOnSharedPreferenceChangeListener(it) }
        circle?.let { wm.removeView(it) }
        circle = null
        super.onDestroy()
    }
}
