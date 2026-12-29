package com.zikr.counter

import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

object AdhanHero {

    private fun two(n: Long): String = if (n < 10) "0" + n else n.toString()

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
        val on = a.prefs.getBoolean(AK.ON, false)

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val ground = ui.dp(if (on) 104 else 170).toFloat()
        box.background = MosqueDrawable(SkyPhase.now(a), ground, ui.d, ui.dp(32).toFloat())
        box.elevation = ui.dp(4).toFloat()
        box.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(18))
        box.setOnClickListener { a.openSub(AdhanPage.build(a)) }

        val top = LinearLayout(a)
        top.orientation = LinearLayout.HORIZONTAL
        top.addView(ui.tv(Hijri.today(a), 13.5f, soft, false))
        top.addView(View(a), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(ui.tv(AdhanCfg.place(a).name, 14f, soft, false))
        box.addView(top)

        val head = ui.tv("الصلاة القادمة", 13.5f, soft, false)
        val name = ui.tv("", 30f, Color.WHITE, true)
        val cd = ui.tv("", 46f, Color.WHITE, true)
        // clock digits + colon in the body font: some display fonts
        // lack the colon glyph and would show a tofu box in the time
        name.typeface = Typeface.create(ui.bodyFace, Typeface.BOLD)
        cd.typeface = Typeface.create(ui.bodyFace, Typeface.BOLD)
        val note = ui.tv("", 13.5f, soft, false)
        box.addView(head, ui.lp(14))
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

        var stateKey = ""
        val h = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                val nx = AdhanSchedule.next(a, now)
                val cur = AdhanSchedule.current(a, now)
                // first hour after the adhan: count up how long ago it was,
                // then fall back to counting down to the next prayer
                val key = (cur?.first ?: -1).toString() + "_" + nx.first + "_" + nx.second
                if (key != stateKey) {
                    stateKey = key
                    chips.paint(nx.first, nx.second, now, cur?.first ?: -1)
                    if (cur != null) {
                        head.text = "فات على صلاة " + AdhanSchedule.label(a, cur.first, cur.second)
                        name.text = AdhanSchedule.label(a, cur.first, cur.second) +
                            "  " + AdhanSchedule.clock(a, cur.second)
                    } else {
                        head.text = "الصلاة القادمة"
                        name.text = AdhanSchedule.label(a, nx.first, nx.second) +
                            "  " + AdhanSchedule.clock(a, nx.second)
                    }
                }
                val frac: Float
                if (cur != null) {
                    val gone = maxOf(0L, now - cur.second) / 1000L
                    cd.text = two(gone / 3600) + ":" + two(gone % 3600 / 60) + ":" + two(gone % 60)
                    note.text = "الصلاة القادمة: " + AdhanSchedule.label(a, nx.first, nx.second) +
                        " " + AdhanSchedule.clock(a, nx.second) +
                        " • باقي " + AdhanSchedule.remain(nx.second - now)
                    frac = ((now - cur.second).toFloat() / AdhanSchedule.ELAPSED_MS).coerceIn(0f, 1f)
                } else {
                    val left = maxOf(0L, nx.second - now) / 1000L
                    cd.text = two(left / 3600) + ":" + two(left % 3600 / 60) + ":" + two(left % 60)
                    note.text = "باقي " + AdhanSchedule.remain(nx.second - now)
                    val pvAt = prev(a, now)
                    frac = ((now - pvAt).toFloat() / maxOf(1L, nx.second - pvAt)).coerceIn(0f, 1f)
                }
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
