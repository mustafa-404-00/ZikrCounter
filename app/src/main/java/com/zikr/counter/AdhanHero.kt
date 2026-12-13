package com.zikr.counter

import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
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

    private class Chips(val a: MainActivity) {
        val ui = a.ui
        val pal = ui.pal
        val row = LinearLayout(a)
        val boxes = ArrayList<LinearLayout>()
        val nm = ArrayList<TextView>()
        val tm = ArrayList<TextView>()
        val ap = ArrayList<TextView>()

        init {
            row.orientation = LinearLayout.HORIZONTAL
            for (k in AdhanSchedule.prayers.indices) {
                val c = LinearLayout(a)
                c.orientation = LinearLayout.VERTICAL
                c.gravity = Gravity.CENTER
                c.setPadding(ui.dp(2), ui.dp(10), ui.dp(2), ui.dp(10))
                val n = ui.tv("", 12f, pal.onAccent, false)
                val t = ui.tv("", 14.5f, pal.onAccent, true)
                val p = ui.tv("", 10.5f, pal.onAccent, false)
                c.addView(n)
                c.addView(t)
                c.addView(p)
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                lp.marginStart = ui.dp(3)
                lp.marginEnd = ui.dp(3)
                row.addView(c, lp)
                boxes.add(c)
                nm.add(n)
                tm.add(t)
                ap.add(p)
            }
        }

        fun paint(nxIdx: Int, nxAt: Long, now: Long) {
            val t = AdhanCfg.times(a, 0)
            for (k in AdhanSchedule.prayers.indices) {
                val i = AdhanSchedule.prayers[k]
                val isNext = i == nxIdx
                val at = if (isNext) nxAt else t[i]
                val parts = AdhanSchedule.clock(a, at).split(" ")
                nm[k].text = AdhanSchedule.label(a, i, at)
                tm[k].text = parts[0]
                ap[k].text = if (parts.size > 1) parts[1] else ""
                val past = !isNext && t[i] <= now
                val fg = when {
                    isNext -> pal.accent
                    past -> ui.withAlpha(pal.onAccent, 150)
                    else -> pal.onAccent
                }
                nm[k].setTextColor(fg)
                tm[k].setTextColor(fg)
                ap[k].setTextColor(fg)
                val bg = if (isNext) pal.onAccent else ui.withAlpha(pal.onAccent, if (past) 22 else 40)
                boxes[k].background = ui.round(bg, 16)
            }
        }
    }

    fun build(a: MainActivity): View {
        val ui = a.ui
        val pal = ui.pal
        val soft = ui.withAlpha(pal.onAccent, 215)
        val wrapH = LinearLayout.LayoutParams.WRAP_CONTENT

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(pal.accent, pal.accent2))
        g.cornerRadius = ui.dp(32).toFloat()
        box.background = g
        if (!ui.dark) box.elevation = ui.dp(4).toFloat()
        box.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(18))
        box.setOnClickListener { a.openSub(AdhanPage.build(a)) }

        val top = LinearLayout(a)
        top.orientation = LinearLayout.HORIZONTAL
        top.addView(ui.tv(AdhanCfg.place(a).name, 14f, soft, false), LinearLayout.LayoutParams(0, wrapH, 1f))
        top.addView(ui.tv(hijri(), 13.5f, soft, false))
        box.addView(top)

        val name = ui.tv("", 30f, pal.onAccent, true)
        val cd = ui.tv("", 46f, pal.onAccent, true)
        val note = ui.tv("", 13.5f, soft, false)
        box.addView(ui.tv("الصلاة القادمة", 13.5f, soft, false), ui.lp(14))
        box.addView(name, ui.lp(2))
        box.addView(cd, ui.lp(2))
        box.addView(note, ui.lp(2))

        val track = FrameLayout(a)
        track.background = ui.round(ui.withAlpha(pal.onAccent, 70), 4)
        val fill = View(a)
        fill.background = ui.round(pal.onAccent, 4)
        track.addView(fill, FrameLayout.LayoutParams(0, ui.dp(6)))
        box.addView(track, ui.lp(12, ui.dp(6)))

        val chips = Chips(a)
        box.addView(chips.row, ui.lp(16))

        if (!a.prefs.getBoolean(AK.ON, false)) {
            val b = ui.btn("فعّل الأذان التلقائي", 0)
            b.background = ui.round(pal.onAccent, 16)
            b.setTextColor(pal.accent)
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
