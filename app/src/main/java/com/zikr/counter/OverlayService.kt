package com.zikr.counter

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        var instance: OverlayService? = null
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    private var circle: TextView? = null
    private lateinit var params: WindowManager.LayoutParams
    private var attached = false

    private var probe: View? = null
    private var menuView: View? = null
    private var targetView: TextView? = null
    private var targetOver = false

    private var count = 0
    private var lastPkg: String? = null
    private val gameCache = HashMap<String, Boolean>()
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var pendingTap: Runnable? = null
    private var idleRunnable: Runnable? = null

    private val goalMsgs = arrayOf(
        "تقبّل الله منك، كمّل على خير",
        "ثبّتك الله، خطوة جميلة",
        "الله يكتب لك الأجر، أحسنت",
        "جزاك الله خيراً، استمر",
        "بارك الله فيك، همّة عالية"
    )

    private val loop = object : Runnable {
        override fun run() {
            evaluate()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    fun isCircleVisible(): Boolean = attached

    fun countFromKey() {
        handler.post { addOne() }
    }

    fun undoFromKey() {
        handler.post { undo() }
    }

    fun celebrate(flags: Int) {
        handler.post {
            if ((flags and Counting.GOAL) != 0) goalReached()
            if ((flags and Counting.DAILY) != 0) dailyReached()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == "TOGGLE") {
            val now = prefs.getBoolean(Keys.PAUSED, false)
            prefs.edit().putBoolean(Keys.PAUSED, !now).apply()
        } else if (action == "STOP") {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences(Prefs.FILE, MODE_PRIVATE)
        prefs.edit().putBoolean(Keys.PAUSED, false).apply()
        count = prefs.getInt(Keys.COUNT, 0)
        startAsForeground()
        buildCircle()

        val l = object : SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
                if (key == Keys.COUNT) {
                    count = prefs.getInt(Keys.COUNT, 0)
                    render()
                } else {
                    applySettings()
                    evaluate()
                }
            }
        }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)

        handler.post(loop)
    }

    @Suppress("DEPRECATION")
    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val builder: Notification.Builder
        if (Build.VERSION.SDK_INT >= 26) {
            nm.deleteNotificationChannel("zikr")
            nm.createNotificationChannel(
                NotificationChannel("zikr_quiet", "الدايرة", NotificationManager.IMPORTANCE_MIN)
            )
            builder = Notification.Builder(this, "zikr_quiet")
        } else {
            builder = Notification.Builder(this)
            builder.setPriority(Notification.PRIORITY_MIN)
        }
        val pf = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            this, 3, Intent(this, MainActivity::class.java), pf
        )
        val n = builder
            .setContentTitle("يقين")
            .setContentText("الدايرة شغّالة")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(open)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_SECRET)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    @Suppress("DEPRECATION")
    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    // ---------------------------------------------------------------- circle

    private fun render() {
        val tv = circle
        if (tv != null) Fx.render(tv, count, prefs)
    }

    private fun buildCircle() {
        val d = resources.displayMetrics.density

        val tv = TextView(this)
        tv.gravity = Gravity.CENTER
        Fx2.style(tv, prefs, d)
        Fx.render(tv, count, prefs)

        params = WindowManager.LayoutParams(
            Cfg.widthPx(prefs, d), Cfg.heightPx(prefs, d), overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        if (prefs.getBoolean(Keys.REMEMBER, true)) {
            params.x = prefs.getInt(Keys.POS_X, 100)
            params.y = prefs.getInt(Keys.POS_Y, 300)
        } else {
            params.x = 100
            params.y = 300
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var wasLong = false

        val longPress = Runnable {
            if (!moved) {
                wasLong = true
                val act = prefs.getInt(Keys.LONG_ACTION, 0)
                if (act == 0) {
                    resetCount()
                    vibrate(150)
                } else if (act == 1) {
                    vibrate(60)
                    showMenu()
                }
            }
        }

        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    wakeUp()
                    startX = params.x
                    startY = params.y
                    touchX = e.rawX
                    touchY = e.rawY
                    moved = false
                    wasLong = false
                    if (prefs.getInt(Keys.LONG_ACTION, 0) != 2) {
                        handler.postDelayed(longPress, prefs.getInt(Keys.LONG_MS, 800).toLong())
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!prefs.getBoolean(Keys.LOCK, false)) {
                        val dx = (e.rawX - touchX).toInt()
                        val dy = (e.rawY - touchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) {
                            moved = true
                            handler.removeCallbacks(longPress)
                        }
                        if (moved) {
                            params.x = startX + dx
                            params.y = startY + dy
                            if (prefs.getBoolean(Keys.DRAG_DISMISS, true)) {
                                showTarget()
                                val over = isOverTarget()
                                setTargetOver(over)
                                if (over) {
                                    val tc = targetCenter()
                                    params.x = tc[0] - params.width / 2
                                    params.y = tc[1] - params.height / 2
                                }
                            }
                            if (attached) {
                                try {
                                    wm.updateViewLayout(tv, params)
                                } catch (ex: Exception) {
                                }
                            }
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPress)
                    if (moved) {
                        val over = targetView != null && targetOver
                        hideTarget()
                        if (over) {
                            dismissCircle(tv, startX, startY)
                        } else {
                            finishMove()
                        }
                    } else if (!wasLong) {
                        onTap()
                    }
                    scheduleIdle()
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    hideTarget()
                }
            }
            true
        }

        circle = tv
    }

    private fun setVisible(v: Boolean) {
        val tv = circle ?: return
        if (v && !attached) {
            try {
                wm.addView(tv, params)
                attached = true
            } catch (e: Exception) {
            }
            scheduleIdle()
        } else if (!v && attached) {
            hideMenu()
            hideTarget()
            try {
                wm.removeView(tv)
            } catch (e: Exception) {
            }
            attached = false
        }
    }

    private fun applySettings() {
        val tv = circle ?: return
        val d = resources.displayMetrics.density
        params.width = Cfg.widthPx(prefs, d)
        params.height = Cfg.heightPx(prefs, d)
        Fx2.style(tv, prefs, d)
        Fx.render(tv, count, prefs)
        if (attached) {
            try {
                wm.updateViewLayout(tv, params)
            } catch (e: Exception) {
            }
        }
        scheduleIdle()
    }

    // ------------------------------------------------------------- counting

    private fun onTap() {
        if (prefs.getBoolean(Keys.UNDO2, false)) {
            val pt = pendingTap
            if (pt != null) {
                handler.removeCallbacks(pt)
                pendingTap = null
                undo()
            } else {
                val r = Runnable {
                    pendingTap = null
                    addOne()
                }
                pendingTap = r
                handler.postDelayed(r, 250)
            }
        } else {
            addOne()
        }
    }

    private fun addOn
