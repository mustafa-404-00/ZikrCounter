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
            nm.createNotificationChannel(
                NotificationChannel("zikr", "Counter", NotificationManager.IMPORTANCE_LOW)
            )
            builder = Notification.Builder(this, "zikr")
        } else {
            builder = Notification.Builder(this)
        }
        val pf = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction("TOGGLE"), pf
        )
        val stop = PendingIntent.getService(
            this, 2, Intent(this, OverlayService::class.java).setAction("STOP"), pf
        )
        val open = PendingIntent.getActivity(
            this, 3, Intent(this, MainActivity::class.java), pf
        )
        val n = builder
            .setContentTitle("الدايرة شغّالة")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_menu_view, "إخفاء / إظهار", toggle)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", stop)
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

    private fun addOne() {
        val ms = prefs.getInt(K2.VIB_MS, 30)
        if (ms > 0) vibrate(ms.toLong())
        if (prefs.getBoolean(K2.TAP_SOUND, false)) {
            circle?.playSoundEffect(SoundEffectConstants.CLICK)
        }
        bump(1)
    }

    private fun undo() {
        if (count > 0) {
            vibrate(60)
            bump(-1)
        }
    }

    private fun resetCount() {
        prefs.edit().putInt(Keys.COUNT, 0).apply()
        count = 0
        render()
    }

    private fun bump(n: Int) {
        val flags = Counting.bump(this, n)
        count = prefs.getInt(Keys.COUNT, 0)
        render()
        if ((flags and Counting.GOAL) != 0) goalReached()
        if ((flags and Counting.DAILY) != 0) dailyReached()
    }

    private fun showBanner(title: String, sub: String, warm: Boolean) {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        val cols = if (warm) {
            intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#EA580C"))
        } else {
            intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#0F766E"))
        }
        val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, cols)
        g.cornerRadius = 24 * d
        box.background = g
        box.setPadding((24 * d).toInt(), (14 * d).toInt(), (24 * d).toInt(), (14 * d).toInt())

        val t = TextView(this)
        t.text = title
        t.textSize = 19f
        t.setTextColor(Color.WHITE)
        t.setTypeface(Typeface.DEFAULT_BOLD)
        t.gravity = Gravity.CENTER
        val s = TextView(this)
        s.text = sub
        s.textSize = 13f
        s.setTextColor(Color.argb(235, 255, 255, 255))
        s.gravity = Gravity.CENTER
        box.addView(t)
        box.addView(s)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.y = (64 * d).toInt()
        try {
            box.alpha = 0f
            box.translationY = -40f * d
            wm.addView(box, lp)
            box.animate().alpha(1f).translationY(0f).setDuration(260).start()
            handler.postDelayed({
                box.animate().alpha(0f).translationY(-30f * d).setDuration(260).withEndAction {
                    try {
                        wm.removeView(box)
                    } catch (e: Exception) {
                    }
                }.start()
            }, 3200)
        } catch (e: Exception) {
            Toast.makeText(applicationContext, title, Toast.LENGTH_LONG).show()
        }
    }

    private fun goalReached() {
        prefs.edit().putInt(K2.ROUNDS, prefs.getInt(K2.ROUNDS, 0) + 1).apply()
        vibratePattern(longArrayOf(0, 120, 80, 120, 80, 260))
        val tv = circle
        if (tv != null) {
            tv.animate().scaleX(1.25f).scaleY(1.25f).setDuration(160).withEndAction {
                tv.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            }.start()
        }
        if (prefs.getBoolean(K2.GOAL_TONE, false)) playTone()
        if (prefs.getBoolean(K2.ENC_ON, true)) {
            showBanner(
                "🎉 ما شاء الله! وصلت لهدفك",
                goalMsgs[(System.currentTimeMillis() % goalMsgs.size).toInt()],
                false
            )
        }
        if (prefs.getBoolean(K2.GOAL_RESET, false)) {
            handler.postDelayed({ resetCount() }, 700)
        }
    }

    private fun dailyReached() {
        val st = Stats.streak(this, prefs.getInt(K2.DAILY_MIN, 33))
        var sub = "لا تقطع السلسلة، ثبّتك الله"
        if (st == 1) sub = "بداية موفقة، كمّل بكرة"
        if (st == 3) sub = "٣ أيام! العادة بتتكوّن"
        if (st == 7) sub = "أسبوع كامل، ما شاء الله"
        if (st == 14) sub = "أسبوعين من الالتزام"
        if (st == 30) sub = "شهر كامل! ثبّتك الله"
        if (st >= 60) sub = "التزام الأبطال، بارك الله فيك"
        if (prefs.getBoolean(K2.ENC_ON, true)) {
            showBanner("🔥 " + st + " يوم متواصل", sub, true)
        }
        vibratePattern(longArrayOf(0, 80, 60, 80))
    }

    // ---------------------------------------------- move / snap / fade / drop

    @Suppress("DEPRECATION")
    private fun screenSize(): IntArray {
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        return intArrayOf(dm.widthPixels, dm.heightPixels)
    }

    private fun isLandscape(): Boolean {
        val s = screenSize()
        return s[0] > s[1]
    }

    private fun finishMove() {
        val tv = circle ?: return
        if (prefs.getBoolean(Keys.SNAP, false)) {
            val screenW = screenSize()[0]
            val w = params.width
            val toLeft = params.x + w / 2 < screenW / 2
            val peek = prefs.getBoolean(Keys.PEEK, false)
            val target = if (toLeft) {
                if (peek) -w / 2 else 0
            } else {
                if (peek) screenW - w / 2 else screenW - w
            }
            val anim = ValueAnimator.ofInt(params.x, target)
            anim.duration = 180
            anim.addUpdateListener { va ->
                params.x = va.animatedValue as Int
                if (attached) {
                    try {
                        wm.updateViewLayout(tv, params)
                    } catch (ex: Exception) {
                    }
                }
            }
            anim.start()
            handler.postDelayed({ savePos() }, 220)
        } else {
            savePos()
        }
    }

    private fun savePos() {
        if (prefs.getBoolean(Keys.REMEMBER, true)) {
            prefs.edit().putInt(Keys.POS_X, params.x).putInt(Keys.POS_Y, params.y).apply()
        }
    }

    private fun targetCenter(): IntArray {
        val d = resources.displayMetrics.density
        val s = screenSize()
        return intArrayOf(s[0] / 2, s[1] - (56 * d).toInt() - (32 * d).toInt())
    }

    private fun isOverTarget(): Boolean {
        val d = resources.displayMetrics.density
        val tc = targetCenter()
        val cx = params.x + params.width / 2
        val cy = params.y + params.height / 2
        val dx = (cx - tc[0]).toDouble()
        val dy = (cy - tc[1]).toDouble()
        return Math.hypot(dx, dy) < 90.0 * d
    }

    private fun showTarget() {
        if (targetView != null) return
        val d = resources.displayMetrics.density
        val t = TextView(this)
        t.text = "✕"
        t.gravity = Gravity.CENTER
        t.textSize = 22f
        t.setTextColor(Color.WHITE)
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(Color.parseColor("#B3000000"))
        t.background = g
        val size = (64 * d).toInt()
        val lp = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = (56 * d).toInt()
        t.alpha = 0f
        try {
            wm.addView(t, lp)
            targetView = t
            targetOver = false
            t.animate().alpha(1f).setDuration(150).start()
        } catch (e: Exception) {
        }
    }

    private fun setTargetOver(over: Boolean) {
        val t = targetView ?: return
        if (over == targetOver) return
        targetOver = over
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(Color.parseColor(if (over) "#E53935" else "#B3000000"))
        t.background = g
        t.animate().scaleX(if (over) 1.3f else 1f).scaleY(if (over) 1.3f else 1f)
            .setDuration(120).start()
        if (over) vibrate(25)
    }

    private fun hideTarget() {
        val t = targetView ?: return
        try {
            wm.removeView(t)
        } catch (e: Exception) {
        }
        targetView = null
        targetOver = false
    }

    private fun dismissCircle(tv: TextView, sx: Int, sy: Int) {
        tv.animate().scaleX(0.2f).scaleY(0.2f).alpha(0f).setDuration(160).withEndAction {
            tv.scaleX = 1f
            tv.scaleY = 1f
            tv.alpha = prefs.getInt(Keys.ALPHA, 90) / 100f
            params.x = sx
            params.y = sy
            if (prefs.getInt(Keys.DISMISS_ACT, 0) == 1) {
                stopSelf()
            } else {
                prefs.edit().putBoolean(Keys.PAUSED, true).apply()
                Toast.makeText(this, "اتخفت، ترجع من الإشعار", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun scheduleIdle() {
        val old = idleRunnable
        if (old != null) handler.removeCallbacks(old)
        if (!prefs.getBoolean(Keys.FADE, false)) return
        val r = Runnable {
            val base = prefs.getInt(Keys.ALPHA, 90) / 100f
            circle?.animate()?.alpha(base * 0.35f)?.setDuration(400)?.start()
        }
        idleRunnable = r
        handler.postDelayed(r, 3000)
    }

    private fun wakeUp() {
        val old = idleRunnable
        if (old != null) handler.removeCallbacks(old)
        val tv = circle ?: return
        tv.animate().cancel()
        tv.alpha = prefs.getInt(Keys.ALPHA, 90) / 100f
    }

    // ------------------------------------------------------------------ menu

    private fun playReminderNow() {
        if (!prefs.getBoolean(Keys.R_ON, false)) {
            Toast.makeText(this, "فعّل التذكير الصوتي الأول من صفحة الذكر", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val i = Intent(this, ReminderService::class.java)
            i.action = "PLAY"
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } catch (e: Exception) {
        }
    }

    private fun showMenu() {
        if (menuView != null) return
        val d = resources.displayMetrics.density

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#F2222826"))
        bg.cornerRadius = 20 * d
        box.background = bg
        val pad = (8 * d).toInt()
        box.setPadding(pad, pad, pad, pad)

        fun item(label: String, action: () -> Unit) {
            val t = TextView(this)
            t.text = label
            t.textSize = 16f
            t.setTextColor(Color.WHITE)
            t.setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (12 * d).toInt())
            t.setOnClickListener {
                hideMenu()
                action()
            }
            box.addView(t)
        }

        item("تصفير العداد") { resetCount() }
        item("تراجع عدّة") { undo() }
        item("شغّل الذكر الآن") { playReminderNow() }
        item("إخفاء مؤقت") { prefs.edit().putBoolean(Keys.PAUSED, true).apply() }
        item("فتح الإعدادات") {
            val i = Intent(this, MainActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        }

        box.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                hideMenu()
            }
            false
        }

        val mp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        mp.gravity = Gravity.CENTER
        try {
            wm.addView(box, mp)
            menuView = box
            handler.postDelayed({ hideMenu() }, 6000)
        } catch (e: Exception) {
        }
    }

    private fun hideMenu() {
        val m = menuView ?: return
        try {
            wm.removeView(m)
        } catch (e: Exception) {
        }
        menuView = null
    }

    // ------------------------------------------------------------ auto-hide

    private fun evaluate() {
        val hide = try {
            computeHide()
        } catch (e: Exception) {
            false
        }
        setVisible(!hide)
        manageProbe()
    }

    private fun computeHide(): Boolean {
        if (prefs.getBoolean(Keys.PAUSED, false)) return true

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return true

        if (prefs.getBoolean(Keys.HIDE_LOCK, true)) {
            val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
            if (km.isKeyguardLocked) return true
        }

        if (prefs.getBoolean(Keys.HIDE_LAND, false) && isLandscape()) return true

        val pkg = foregroundPackage()
        if (pkg != null && pkg != packageName) {
            if (prefs.getBoolean(Keys.SHOW_ONLY, false)) {
                val allowed = prefs.getStringSet(Keys.SHOW_APPS, null)
                if (allowed == null || !allowed.contains(pkg)) return true
            } else {
                val hidden = prefs.getStringSet(Keys.HIDE_APPS, null)
                if (hidden != null && hidden.contains(pkg)) return true
            }
            if (prefs.getBoolean(Keys.HIDE_GAMES, true) && isGame(pkg)) return true
        }

        if (prefs.getBoolean(Keys.HIDE_FULL, false) && isFullscreen()) return true
        return false
    }

    @Suppress("DEPRECATION")
    private fun foregroundPackage(): String? {
        if (!hasUsageAccess(this)) return null
        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val from = if (lastPkg == null) now - 3600000L else now - 15000L
        val events = usm.queryEvents(from, now)
        val e = UsageEvents.Event()
        var last = lastPkg
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                last = e.packageName
            }
        }
        lastPkg = last
        return last
    }

    @Suppress("DEPRECATION")
    private fun isGame(pkg: String): Boolean {
        val cached = gameCache[pkg]
        if (cached != null) return cached
        var g = false
        try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            if (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME) {
                g = true
            }
            if ((ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
                g = true
            }
        } catch (e: Exception) {
        }
        gameCache[pkg] = g
        return g
    }

    private fun manageProbe() {
        val need = prefs.getBoolean(Keys.HIDE_FULL, false)
        if (need && probe == null) {
            val v = View(this)
            val lp = WindowManager.LayoutParams(
                1, 1, overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            try {
                wm.addView(v, lp)
                probe = v
            } catch (e: Exception) {
            }
        } else if (!need && probe != null) {
            val p = probe
            if (p != null) {
                try {
                    wm.removeView(p)
                } catch (e: Exception) {
                }
            }
            probe = null
        }
    }

    private fun isFullscreen(): Boolean {
        val v = probe ?: return false
        if (!v.isAttachedToWindow || v.width == 0) return false
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        return loc[1] <= 0
    }

    // --------------------------------------------------------- tone / vibrate

    private fun playTone() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val r = RingtoneManager.getRingtone(applicationContext, uri)
            if (r != null) r.play()
        } catch (e: Exception) {
        }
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

    @Suppress("DEPRECATION")
    private fun vibratePattern(p: LongArray) {
        if (Build.VERSION.SDK_INT >= 31) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(p, -1))
        } else {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createWaveform(p, -1))
            } else {
                v.vibrate(p, -1)
            }
        }
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(loop)
        val ir = idleRunnable
        if (ir != null) handler.removeCallbacks(ir)
        val pt = pendingTap
        if (pt != null) handler.removeCallbacks(pt)
        hideMenu()
        hideTarget()
        val l = listener
        if (l != null) prefs.unregisterOnSharedPreferenceChangeListener(l)
        val tv = circle
        if (tv != null && attached) {
            try {
                wm.removeView(tv)
            } catch (e: Exception) {
            }
        }
        attached = false
        val p = probe
        if (p != null) {
            try {
                wm.removeView(p)
            } catch (e: Exception) {
            }
        }
        probe = null
        circle = null
        super.onDestroy()
    }
}
