package com.zikr.counter

import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import java.util.Date
import java.util.Locale

object AdhanHero {

    private fun two(n: Long): String = if (n < 10) "0" + n else n.toString()

    private fun hijri(): String {
        return try {
            val cal = android.icu.util.IslamicCalendar()
            cal.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            val f = android.icu.text.SimpleDateFormat("d MMMM y", Locale("ar"))
            f.calendar = cal
            f.format(Date()) + " هـ"
        } catch (e: Throwable) {
            ""
        }
    }

    private fun phase(a: MainActivity, now: Long): Int {
        val t = AdhanCfg.times(a, 0)
        return when {
            now < t[0] -> 0
            now < t[1] -> 1
            now < t[3] -> 2
            now < t[4] -> 3
            now < t[5] -> 4
            else -> 0
        }
    }

    private fun prev(a: MainActivity, now: Long): Long {
        var best = now - 6 * 3600000L
        for (off in -1..0) {
            val t = AdhanCfg.times(a, off)
            for (i in AdhanSchedule.prayers) {
                if (t[i] <= now && t[i] > best) best = t[i]
            }
        }
        return best
    }

    private fun enable(a: MainActivity) {
        Prefs.setBool(a, AK.ON, true)
        if (Build.VERSION.SDK_INT >= 33 &&
            a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) {
            a.requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
        AdhanService.sync(a)
        a.closeSub()
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val soft = ui.withAlpha(Color.WHITE, 215)
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT
        val now0 = System.currentTimeMillis()
        val on = a.prefs.getBoolean(AK.ON, false)

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val ground = ui.dp(if (on) 104 else 170).toFloat()
        box.background = MosqueDrawable(phase(a, now0), ground, ui.d, ui.dp(32).toFloat())
        box.elevation = ui.dp(4).toFloat()
        box.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(18))
        box.setOnClickListener { a.openSub(AdhanPage.build(a)) }

        val top = LinearLayout(a)
        top.orientation = LinearLayout.HORIZONTAL
        top.addView(ui.tv(AdhanCfg.place(a).name, 14f, soft, false), LinearLayout.LayoutParams(0, wrap, 1f))
        top.addView(ui.tv(hijri(), 13.5f, soft, false))
        box.addView(top)

        val name = ui.tv("", 30f, Color.WHITE, true)
        val cd = ui.tv("", 46f, Color.WHITE, true)
        val note = ui.tv("", 13.5f, soft, false)
        box.addView(ui.tv("الصلاة القادمة", 13.5f, soft, false), ui.lp(14))
        box.addView(name, ui.lp(2))
        box.addView(cd, ui.lp(2))
        box.addView(note, ui.lp(2))

        val track = FrameLayout(a)
        track.background = ui.round(ui.withAlpha(Color.WHITE, 70), 4)
        val fill = View(a)
        fill.background = ui.round(Color.WHITE, 4)
        track.addView(fill, FrameLayout.LayoutParams(0, ui.dp(6)))
        box.addView(track, ui.lp(12, ui.dp(6)))

        val chips = AdhanChips(a)
        box.addView(chips.row, ui.lp(54))

        if (!on) {
            val b = ui.btn("فعّل الأذان التلقائي", 0)
            b.background = ui.round(Color.WHITE, 16)
            b.setTextColor(Color.parseColor("#0F2A52"))
            b.setOnClickListener { enable(a) }
            box.addView(b, ui.lp(14, ui.dp(50)))
        }

        var nxIdx = -1
        var nxAt = 0L
        var pvAt = 0L
        val h = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                if (nxIdx < 0 || now >= nxAt) {
                    val nx = AdhanSchedule.next(a, now)
                    nxIdx = nx.first
                    nxAt = nx.second
                    pvAt = prev(a, now)
                    chips.paint(nxIdx, nxAt, now)
                    name.text = AdhanSchedule.label(a, nxIdx, nxAt) + "  " + AdhanSchedule.clock(a, nxAt)
                }
                val left = maxOf(0L, nxAt - now) / 1000L
                cd.text = two(left / 3600) + ":" + two(left % 3600 / 60) + ":" + two(left % 60)
                note.text = "باقي " + AdhanSchedule.remain(nxAt - now)
                val frac = ((now - pvAt).toFloat() / maxOf(1L, nxAt - pvAt)).coerceIn(0f, 1f)
                val w = (track.width * frac).toInt()
                val lp = fill.layoutParams
                if (lp.width != w) {
                    lp.width = w
                    fill.layoutParams = lp
                }
                h.postDelayed(this, 1000)
            }
        }
        box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                h.removeCallbacks(tick)
                h.post(tick)
            }

            override fun onViewDetachedFromWindow(v: View) {
                h.removeCallbacks(tick)
            }
        })
        return box
    }
}
